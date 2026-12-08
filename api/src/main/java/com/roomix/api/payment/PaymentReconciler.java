package com.roomix.api.payment;

import com.roomix.api.dto.response.PaymentStatusDto;
import com.roomix.api.entity.Payment;
import com.roomix.api.entity.PaymentRefund;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.enums.PaymentPurpose;
import com.roomix.api.entity.enums.PaymentStatus;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.entity.enums.RoomStatus;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
import com.roomix.api.repository.PaymentRefundRepository;
import com.roomix.api.repository.PaymentRepository;
import com.roomix.api.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

/**
 * Aplica a la base de datos el estado de un pago informado por Mercado Pago.
 *
 * <p>Es la única pieza que cambia el estado de un pago, la use el webhook o la vuelta del
 * comprador. Reglas:
 * <ul>
 *   <li>Idempotente: procesar dos veces el mismo pago no repite efectos.</li>
 *   <li>Un pago COMPLETED no retrocede (p. ej. un intento rechazado anterior que llega tarde);
 *       solo puede pasar a REFUNDED.</li>
 *   <li>Solo se acepta como COMPLETED si el monto y la moneda coinciden con lo esperado.</li>
 *   <li>Un pago de reserva solo se aplica si la reserva sigue aprobada: si el propietario la canceló
 *       mientras el inquilino pagaba, el cobro queda marcado para reembolso y el cuarto no cambia.</li>
 *   <li>Cada cobro que no se aplica (monto distinto, reserva no vigente, cobro duplicado) queda en
 *       payment_refunds hasta que Mercado Pago avisa que se devolvió: varios cobros del mismo concepto no se
 *       tapan entre sí.</li>
 *   <li>La devolución de un cobro que no es el aplicado no deshace el pago.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentReconciler {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Mercado Pago cobró un monto distinto al esperado. */
    public static final String DETAIL_AMOUNT_MISMATCH = PaymentRefund.REASON_AMOUNT_MISMATCH;
    /** Mercado Pago cobró una reserva que ya no estaba aprobada (cancelada o rechazada). */
    public static final String DETAIL_BOOKING_NOT_ACTIVE = PaymentRefund.REASON_BOOKING_NOT_ACTIVE;
    /** Otro cobro aprobado de un concepto ya pagado: solo se registra en payment_refunds, el pago no cambia. */
    public static final String DETAIL_DUPLICATE = PaymentRefund.REASON_DUPLICATE;
    /** Mercado Pago cobró una publicación que ya no tenía costo (gratis por la primera o por precio 0). */
    public static final String DETAIL_PUBLICATION_FREE = PaymentRefund.REASON_PUBLICATION_FREE;
    /** Mercado Pago cobró una publicación que ya se eliminó (el pago quedó sin cuarto, V13). */
    public static final String DETAIL_PUBLICATION_DELETED = PaymentRefund.REASON_PUBLICATION_DELETED;
    /** Detalles con los que el pago queda «en revisión» para el comprador hasta que se devuelva el cobro. */
    public static final Set<String> NEEDS_REFUND_DETAILS =
            Set.of(DETAIL_AMOUNT_MISMATCH, DETAIL_BOOKING_NOT_ACTIVE, DETAIL_PUBLICATION_FREE, DETAIL_PUBLICATION_DELETED);

    private final PaymentRepository paymentRepository;
    private final PaymentRefundRepository refundRepository;
    private final RoomRepository roomRepository;
    private final ApplicationEventPublisher events;

    /** Resultado de la conciliación más los correos autorizados a ver el pago. */
    public record Result(PaymentStatusDto status, Set<String> allowedEmails) {
    }

    @Transactional
    public Optional<Result> apply(PaymentInfo info) {
        if (info == null || info.externalReference() == null) {
            log.warn("Pago de Mercado Pago sin external_reference; se ignora.");
            return Optional.empty();
        }
        Optional<Payment> found = paymentRepository.findByExternalReferenceForUpdate(info.externalReference());
        if (found.isEmpty()) {
            log.warn("Pago de Mercado Pago {} con referencia desconocida {}; se ignora.", info.id(), info.externalReference());
            return Optional.empty();
        }
        Payment payment = found.get();
        PaymentStatus previous = payment.getStatus();
        PaymentStatus incoming = mapStatus(info.status());
        String detail = info.statusDetail();
        String providerId = String.valueOf(info.id());
        boolean sameAttempt = providerId.equals(payment.getProviderPaymentId());
        boolean alreadySettled = previous == PaymentStatus.COMPLETED || previous == PaymentStatus.REFUNDED;

        if (incoming == PaymentStatus.REFUNDED) {
            markRefunded(providerId);
            if (!sameAttempt) {
                // Se devolvió otro cobro (duplicado o no aplicado): el pago que vale no cambia.
                log.info("Cobro MP {} de {} reembolsado; el pago aplicado ({}) no cambia.",
                        info.id(), payment.getExternalReference(), payment.getProviderPaymentId());
                return Optional.of(describe(payment));
            }
        } else if (incoming == PaymentStatus.COMPLETED) {
            String refundReason = null;
            if (!amountMatches(payment, info)) {
                log.error("Monto/moneda no coinciden para {}: esperado {} {}, recibido {} {} (pago MP {}). Requiere reembolso.",
                        payment.getExternalReference(), payment.getAmount(), payment.getCurrency(),
                        info.transactionAmount(), info.currencyId(), info.id());
                refundReason = DETAIL_AMOUNT_MISMATCH;
            } else if (alreadySettled && !sameAttempt) {
                log.error("Segundo cobro aprobado para {} (pago MP {}; el aplicado es {}). Requiere reembolso.",
                        payment.getExternalReference(), info.id(), payment.getProviderPaymentId());
                refundReason = DETAIL_DUPLICATE;
            } else if (!alreadySettled && !bookingStillActive(payment)) {
                log.error("Mercado Pago cobró {} (pago MP {}) pero la reserva está {}: no se aplica. Requiere reembolso.",
                        payment.getExternalReference(), info.id(),
                        payment.getReservation() != null ? payment.getReservation().getStatus() : "eliminada");
                refundReason = DETAIL_BOOKING_NOT_ACTIVE;
            } else if (!alreadySettled && publicationDeleted(payment)) {
                log.error("Mercado Pago cobró {} (pago MP {}) pero la publicación ya se eliminó: no se aplica. Requiere reembolso.",
                        payment.getExternalReference(), info.id());
                refundReason = DETAIL_PUBLICATION_DELETED;
            } else if (!alreadySettled && publicationAlreadyCovered(payment)) {
                log.error("Mercado Pago cobró {} (pago MP {}) pero la publicación ya no tenía costo: no se aplica. Requiere reembolso.",
                        payment.getExternalReference(), info.id());
                refundReason = DETAIL_PUBLICATION_FREE;
            }
            if (refundReason != null) {
                recordRefund(payment, info, refundReason);
                incoming = PaymentStatus.FAILED;
                detail = refundReason;
            }
        }

        if (alreadySettled && !(previous == PaymentStatus.COMPLETED && incoming == PaymentStatus.REFUNDED)) {
            // Ya pagado (o reembolsado): las notificaciones tardías de otros intentos no lo cambian.
            return Optional.of(describe(payment));
        }

        boolean pendingRefund = payment.getStatusDetail() != null
                && NEEDS_REFUND_DETAILS.contains(payment.getStatusDetail());
        if (pendingRefund && !sameAttempt && incoming != PaymentStatus.COMPLETED) {
            // Un intento rechazado o pendiente no tapa el aviso de revisión que ve el comprador
            // (el cobro por devolver ya está en payment_refunds).
            log.warn("Aviso del pago MP {} ignorado: {} tiene el cobro {} pendiente de reembolso.",
                    info.id(), payment.getExternalReference(), payment.getProviderPaymentId());
            return Optional.of(describe(payment));
        }

        payment.setStatus(incoming);
        payment.setStatusDetail(detail);
        payment.setProviderPaymentId(providerId);
        if (info.paymentMethodId() != null) {
            payment.setPaymentMethod(info.paymentMethodId());
        }

        if (incoming == PaymentStatus.COMPLETED) {
            payment.setPaidAt(toLima(info));
            applyCompletedEffects(payment);
            log.info("Pago {} acreditado (MP {}, {} {}).", payment.getExternalReference(), info.id(),
                    payment.getAmount(), payment.getCurrency());
        } else if (incoming == PaymentStatus.REFUNDED && previous == PaymentStatus.COMPLETED) {
            revertCompletedEffects(payment);
            log.warn("Pago {} reembolsado (MP {}).", payment.getExternalReference(), info.id());
        }

        paymentRepository.save(payment);

        if (incoming == PaymentStatus.COMPLETED) {
            events.publishEvent(new PaymentCompletedEvent(payment.getId(), payment.getPurpose(),
                    payment.getReservation() != null ? payment.getReservation().getId() : null,
                    payment.getRoom() != null ? payment.getRoom().getId() : null));
        }
        return Optional.of(describe(payment));
    }

    /** Guarda el cobro para que el administrador lo devuelva. Idempotente: un cobro se registra una vez. */
    private void recordRefund(Payment payment, PaymentInfo info, String reason) {
        String providerId = String.valueOf(info.id());
        if (refundRepository.findByProviderPaymentId(providerId).isPresent()) {
            return;
        }
        refundRepository.save(PaymentRefund.builder()
                .payment(payment)
                .providerPaymentId(providerId)
                .amount(info.transactionAmount() != null ? info.transactionAmount() : payment.getAmount())
                .currency(info.currencyId() != null ? info.currencyId().toUpperCase() : payment.getCurrency())
                .paymentMethod(info.paymentMethodId())
                .reason(reason)
                .chargedAt(toLima(info))
                .build());
    }

    /** Mercado Pago informó la devolución de un cobro: deja de estar pendiente. */
    private void markRefunded(String providerId) {
        refundRepository.findByProviderPaymentId(providerId)
                .filter(r -> r.getRefundedAt() == null)
                .ifPresent(r -> {
                    r.setRefundedAt(LocalDateTime.now(LIMA));
                    refundRepository.save(r);
                    log.info("Cobro MP {} devuelto ({}).", providerId, r.getReason());
                });
    }

    private static LocalDateTime toLima(PaymentInfo info) {
        return info.dateApproved() != null
                ? info.dateApproved().atZoneSameInstant(LIMA).toLocalDateTime()
                : LocalDateTime.now(LIMA);
    }

    /** Estados de Mercado Pago -> estados internos. */
    static PaymentStatus mapStatus(String mpStatus) {
        if (mpStatus == null) return PaymentStatus.PENDING;
        return switch (mpStatus) {
            case "approved" -> PaymentStatus.COMPLETED;
            case "rejected", "cancelled" -> PaymentStatus.FAILED;
            case "refunded", "charged_back" -> PaymentStatus.REFUNDED;
            default -> PaymentStatus.PENDING; // pending, in_process, authorized, in_mediation
        };
    }

    private static boolean amountMatches(Payment payment, PaymentInfo info) {
        return info.transactionAmount() != null
                && info.transactionAmount().compareTo(payment.getAmount()) == 0
                && payment.getCurrency().equalsIgnoreCase(info.currencyId());
    }

    /** Un pago de reserva solo vale mientras la reserva siga aprobada por el propietario (y exista). */
    private static boolean bookingStillActive(Payment payment) {
        return payment.getPurpose() != PaymentPurpose.BOOKING
                || payment.getReservation() != null
                && payment.getReservation().getStatus() == ReservationStatus.CONFIRMED;
    }

    /** La publicación que se iba a pagar se eliminó: el pago quedó en el historial sin cuarto (V13). */
    private static boolean publicationDeleted(Payment payment) {
        return payment.getPurpose() == PaymentPurpose.ROOM_PUBLICATION && payment.getRoom() == null;
    }

    /**
     * La publicación ya figura pagada sin que este pago se haya aplicado: quedó gratis (primera publicación o
     * precio 0) mientras el propietario tenía un pago en curso.
     */
    private static boolean publicationAlreadyCovered(Payment payment) {
        return payment.getPurpose() == PaymentPurpose.ROOM_PUBLICATION && payment.getRoom().isPublicationFeePaid();
    }

    private void applyCompletedEffects(Payment payment) {
        if (isOrphan(payment)) {
            return; // solo llega aquí un pago ya aplicado antes de borrar su publicación
        }
        if (payment.getPurpose() == PaymentPurpose.BOOKING) {
            Room room = payment.getReservation().getRoom();
            room.setStatus(RoomStatus.RENTED);
            roomRepository.save(room);
        } else {
            Room room = payment.getRoom();
            room.setPublicationFeePaid(true);
            room.setPaymentMethod("MERCADO_PAGO");
            room.setPaymentReference(payment.getProviderPaymentId());
            roomRepository.save(room);
        }
    }

    private void revertCompletedEffects(Payment payment) {
        if (isOrphan(payment)) {
            return; // la publicación o la reserva ya no existen: no hay nada que deshacer
        }
        if (payment.getPurpose() == PaymentPurpose.BOOKING) {
            Room room = payment.getReservation().getRoom();
            if (room.getStatus() == RoomStatus.RENTED) {
                room.setStatus(RoomStatus.AVAILABLE);
                roomRepository.save(room);
            }
        } else {
            Room room = payment.getRoom();
            room.setPublicationFeePaid(false);
            roomRepository.save(room);
        }
    }

    /** El pago perdió su cuarto o su reserva porque se eliminó la publicación (V13). */
    public static boolean isOrphan(Payment payment) {
        return payment.getPurpose() == PaymentPurpose.BOOKING ? payment.getReservation() == null : payment.getRoom() == null;
    }

    /**
     * Debe llamarse dentro de una transacción (navega relaciones LAZY). Un pago huérfano no tiene a quién mostrarse:
     * solo lo ve el administrador en el historial de cobros.
     */
    public static Result describe(Payment payment) {
        boolean booking = payment.getPurpose() == PaymentPurpose.BOOKING;
        PaymentStatusDto.PaymentStatusDtoBuilder dto = PaymentStatusDto.builder()
                .paymentId(payment.getId())
                .purpose(payment.getPurpose())
                .status(payment.getStatus())
                .statusDetail(payment.getStatusDetail())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .providerPaymentId(payment.getProviderPaymentId())
                .paidAt(payment.getPaidAt());
        if (isOrphan(payment)) {
            String title = payment.getTargetTitle() != null ? payment.getTargetTitle() : payment.getExternalReference();
            dto.concept((booking ? "Reserva de publicación eliminada: " : "Publicación eliminada: ") + title);
            return new Result(dto.build(), Set.of());
        }
        Room room = booking ? payment.getReservation().getRoom() : payment.getRoom();
        String ownerEmail = room.getProperty().getOwner().getEmail();
        Set<String> allowed = booking
                ? Set.of(payment.getReservation().getTenant().getEmail(), ownerEmail)
                : Set.of(ownerEmail);
        dto.reservationId(booking ? payment.getReservation().getId() : null)
                .roomId(room.getId())
                .concept(booking ? "Reserva: " + room.getTitle() : "Publicación: " + room.getTitle());
        return new Result(dto.build(), allowed);
    }
}
