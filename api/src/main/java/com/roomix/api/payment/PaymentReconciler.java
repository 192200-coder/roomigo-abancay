package com.roomix.api.payment;

import com.roomix.api.dto.response.PaymentStatusDto;
import com.roomix.api.entity.Payment;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.enums.PaymentPurpose;
import com.roomix.api.entity.enums.PaymentStatus;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.entity.enums.RoomStatus;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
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
 *   <li>Un cobro marcado para reembolso no se pierde: los avisos de otros intentos no lo sobrescriben.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentReconciler {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Mercado Pago cobró un monto distinto al esperado. */
    public static final String DETAIL_AMOUNT_MISMATCH = "monto_no_coincide";
    /** Mercado Pago cobró una reserva que ya no estaba aprobada (cancelada o rechazada). */
    public static final String DETAIL_BOOKING_NOT_ACTIVE = "reserva_no_vigente";
    /** Cobros hechos en Mercado Pago que RoomiGo no aplicó: hay que reembolsarlos. */
    public static final Set<String> NEEDS_REFUND_DETAILS = Set.of(DETAIL_AMOUNT_MISMATCH, DETAIL_BOOKING_NOT_ACTIVE);

    private final PaymentRepository paymentRepository;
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

        if (incoming == PaymentStatus.COMPLETED && !amountMatches(payment, info)) {
            log.error("Monto/moneda no coinciden para {}: esperado {} {}, recibido {} {} (pago MP {}). Requiere reembolso.",
                    payment.getExternalReference(), payment.getAmount(), payment.getCurrency(),
                    info.transactionAmount(), info.currencyId(), info.id());
            incoming = PaymentStatus.FAILED;
            detail = DETAIL_AMOUNT_MISMATCH;
        } else if (incoming == PaymentStatus.COMPLETED && previous != PaymentStatus.COMPLETED
                && !bookingStillActive(payment)) {
            log.error("Mercado Pago cobró {} (pago MP {}) pero la reserva está {}: no se aplica. Requiere reembolso.",
                    payment.getExternalReference(), info.id(), payment.getReservation().getStatus());
            incoming = PaymentStatus.FAILED;
            detail = DETAIL_BOOKING_NOT_ACTIVE;
        }

        boolean locked = previous == PaymentStatus.COMPLETED && incoming != PaymentStatus.REFUNDED;
        if (locked || previous == PaymentStatus.REFUNDED) {
            // Ya pagado (o reembolsado): ignorar notificaciones tardías de otros intentos.
            if (incoming == PaymentStatus.COMPLETED && !sameAttempt) {
                log.error("Segundo cobro aprobado para {} (pago MP {}; el aplicado es {}). Requiere reembolso en Mercado Pago.",
                        payment.getExternalReference(), info.id(), payment.getProviderPaymentId());
            }
            return Optional.of(describe(payment));
        }

        boolean pendingRefund = payment.getStatusDetail() != null
                && NEEDS_REFUND_DETAILS.contains(payment.getStatusDetail());
        if (pendingRefund && !sameAttempt && incoming != PaymentStatus.COMPLETED) {
            // Un intento rechazado o pendiente no debe tapar un cobro que todavía hay que devolver.
            log.warn("Aviso del pago MP {} ignorado: {} tiene el cobro {} pendiente de reembolso.",
                    info.id(), payment.getExternalReference(), payment.getProviderPaymentId());
            return Optional.of(describe(payment));
        }
        if (pendingRefund && !sameAttempt) {
            log.error("{} se pagó (pago MP {}) con el cobro {} aún pendiente de reembolso en Mercado Pago.",
                    payment.getExternalReference(), info.id(), payment.getProviderPaymentId());
        }

        payment.setStatus(incoming);
        payment.setStatusDetail(detail);
        payment.setProviderPaymentId(providerId);
        if (info.paymentMethodId() != null) {
            payment.setPaymentMethod(info.paymentMethodId());
        }

        if (incoming == PaymentStatus.COMPLETED) {
            payment.setPaidAt(info.dateApproved() != null
                    ? info.dateApproved().atZoneSameInstant(LIMA).toLocalDateTime()
                    : LocalDateTime.now(LIMA));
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

    /** Un pago de reserva solo vale mientras la reserva siga aprobada por el propietario. */
    private static boolean bookingStillActive(Payment payment) {
        return payment.getPurpose() != PaymentPurpose.BOOKING
                || payment.getReservation().getStatus() == ReservationStatus.CONFIRMED;
    }

    private void applyCompletedEffects(Payment payment) {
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

    /** Debe llamarse dentro de una transacción (navega relaciones LAZY). */
    public static Result describe(Payment payment) {
        boolean booking = payment.getPurpose() == PaymentPurpose.BOOKING;
        Room room = booking ? payment.getReservation().getRoom() : payment.getRoom();
        String ownerEmail = room.getProperty().getOwner().getEmail();
        Set<String> allowed = booking
                ? Set.of(payment.getReservation().getTenant().getEmail(), ownerEmail)
                : Set.of(ownerEmail);
        PaymentStatusDto dto = PaymentStatusDto.builder()
                .paymentId(payment.getId())
                .purpose(payment.getPurpose())
                .reservationId(booking ? payment.getReservation().getId() : null)
                .roomId(room.getId())
                .concept(booking ? "Reserva: " + room.getTitle() : "Publicación: " + room.getTitle())
                .status(payment.getStatus())
                .statusDetail(payment.getStatusDetail())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .providerPaymentId(payment.getProviderPaymentId())
                .paidAt(payment.getPaidAt())
                .build();
        return new Result(dto, allowed);
    }
}
