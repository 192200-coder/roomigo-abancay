package com.roomix.api.service.impl;

import com.roomix.api.dto.response.CheckoutResponseDto;
import com.roomix.api.dto.response.PaymentGatewayStatusDto;
import com.roomix.api.dto.response.PaymentStatusDto;
import com.roomix.api.entity.Payment;
import com.roomix.api.entity.PaymentRefund;
import com.roomix.api.entity.Reservation;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.PaymentPurpose;
import com.roomix.api.entity.enums.PaymentStatus;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.payment.MercadoPagoAccount;
import com.roomix.api.payment.MercadoPagoClient;
import com.roomix.api.payment.MercadoPagoModels.AccountInfo;
import com.roomix.api.payment.MercadoPagoModels.BackUrls;
import com.roomix.api.payment.MercadoPagoModels.Item;
import com.roomix.api.payment.MercadoPagoModels.Payer;
import com.roomix.api.payment.MercadoPagoModels.PaymentInfo;
import com.roomix.api.payment.MercadoPagoModels.PreferenceRequest;
import com.roomix.api.payment.MercadoPagoModels.PreferenceResponse;
import com.roomix.api.payment.MercadoPagoProperties;
import com.roomix.api.payment.PaymentReconciler;
import com.roomix.api.repository.PaymentRefundRepository;
import com.roomix.api.repository.PaymentRepository;
import com.roomix.api.repository.ReservationRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.service.PaymentService;
import com.roomix.api.service.PublicationFeeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private static final String RETURN_PATH = "/?pago=resultado";
    /** Categoría de Mercado Pago (GET /item_categories): mejora la aprobación de pagos. */
    private static final String ITEM_CATEGORY = "services";
    /**
     * Vigencia del enlace de pago y de los códigos en efectivo (PagoEfectivo, PayCash). Acota el tiempo en
     * que un pago puede llegar después de que la reserva cambió o se pagó por otro medio.
     */
    private static final Duration CHECKOUT_VALIDITY = Duration.ofHours(24);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter MP_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentRefundRepository refundRepository;
    private final MercadoPagoClient mercadoPago;
    private final MercadoPagoProperties properties;
    private final PaymentReconciler reconciler;
    private final MercadoPagoAccount account;
    private final PublicationFeeService publicationFees;

    @Override
    @Transactional
    public CheckoutResponseDto startBookingCheckout(Long reservationId, String tenantEmail) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada"));
        if (!reservation.getTenant().getEmail().equalsIgnoreCase(tenantEmail)) {
            throw new AccessDeniedException("Solo el inquilino de la reserva puede pagarla.");
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BadRequestException("Solo puedes pagar una reserva aprobada por el propietario.");
        }

        Payment payment = paymentRepository.findByReservationId(reservationId)
                .orElseGet(() -> Payment.builder()
                        .purpose(PaymentPurpose.BOOKING)
                        .reservation(reservation)
                        .externalReference("BOOKING-" + reservationId)
                        .paymentMethod("MERCADO_PAGO")
                        .build());
        ensureNotPaid(payment, "Esta reserva ya fue pagada.");
        payment.setAmount(reservation.getInitialPayment());

        Room room = reservation.getRoom();
        String months = reservation.getMonths() + (reservation.getMonths() == 1 ? " mes" : " meses");
        Item item = new Item(payment.getExternalReference(),
                "Reserva: " + room.getTitle(),
                "Primer mes + depósito. Contrato de " + months + " desde " + reservation.getStartDate(),
                ITEM_CATEGORY, 1, payment.getCurrency(), payment.getAmount());

        return checkout(payment, item, reservation.getTenant());
    }

    @Override
    @Transactional
    public CheckoutResponseDto startPublicationCheckout(Long roomId, String ownerEmail) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Habitación no encontrada"));
        if (!room.getProperty().getOwner().getEmail().equalsIgnoreCase(ownerEmail)) {
            throw new AccessDeniedException("Solo el propietario puede pagar la publicación de este cuarto.");
        }
        if (room.isPublicationFeePaid()) {
            throw new ConflictException("La publicación de este cuarto ya está pagada.");
        }

        Payment payment = paymentRepository.findByRoomId(roomId)
                .orElseGet(() -> Payment.builder()
                        .purpose(PaymentPurpose.ROOM_PUBLICATION)
                        .room(room)
                        .externalReference("PUBLICATION-" + roomId)
                        .paymentMethod("MERCADO_PAGO")
                        .build());
        ensureNotPaid(payment, "La publicación de este cuarto ya está pagada.");
        BigDecimal fee = room.getPublicationFeeAmount() != null ? room.getPublicationFeeAmount() : publicationFees.currentFee();
        if (fee.signum() <= 0) {
            throw new ConflictException("Esta publicación no tiene costo.");
        }
        payment.setAmount(fee);

        Item item = new Item(payment.getExternalReference(),
                "Publicación: " + room.getTitle(),
                "Tarifa de publicación en RoomiGo Abancay",
                ITEM_CATEGORY, 1, payment.getCurrency(), payment.getAmount());

        return checkout(payment, item, room.getProperty().getOwner());
    }

    @Override
    public PaymentStatusDto confirmReturn(String providerPaymentId, String userEmail) {
        PaymentInfo info = mercadoPago.getPayment(requireNumericId(providerPaymentId));
        PaymentReconciler.Result result = reconciler.apply(info)
                .orElseThrow(() -> new ResourceNotFoundException("El pago no corresponde a ninguna operación de RoomiGo."));
        if (result.allowedEmails().isEmpty()) {
            // Pago de una publicación que se eliminó: queda en el historial y, si hubo cobro, para devolver.
            throw new ConflictException("La publicación de este pago ya no existe. Si se te cobró, te devolveremos el dinero.");
        }
        boolean allowed = result.allowedEmails().stream().anyMatch(e -> e.equalsIgnoreCase(userEmail));
        if (!allowed) {
            throw new AccessDeniedException("No tienes permiso para ver este pago.");
        }
        return result.status();
    }

    @Override
    public void handlePaymentNotification(String providerPaymentId) {
        PaymentInfo info = mercadoPago.getPayment(requireNumericId(providerPaymentId));
        reconciler.apply(info);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentGatewayStatusDto getGatewayStatus() {
        Optional<AccountInfo> info = account.account();
        String base = trimTrailingSlash(properties.backUrlBase());
        List<PaymentGatewayStatusDto.Method> methods = account.paymentMethods().stream()
                .map(m -> new PaymentGatewayStatusDto.Method(m.id(), m.name(), m.paymentTypeId()))
                .toList();
        return PaymentGatewayStatusDto.builder()
                .configured(properties.isConfigured())
                .testAccount(info.map(AccountInfo::isTestUser).orElse(null))
                .accountNickname(info.map(AccountInfo::nickname).orElse(null))
                .siteId(info.map(AccountInfo::siteId).orElse(null))
                .returnUrl(base.isEmpty() ? null : base + RETURN_PATH)
                .autoReturnEnabled(properties.isHttps(base))
                .webhookUrl(properties.webhookUrl())
                .webhookEnabled(properties.isHttps(properties.webhookUrl()))
                .webhookSecretConfigured(properties.hasWebhookSecret())
                .paymentMethods(methods)
                .completedCount(paymentRepository.countByStatus(PaymentStatus.COMPLETED))
                .pendingCount(paymentRepository.countByStatus(PaymentStatus.PENDING))
                .failedCount(paymentRepository.countByStatus(PaymentStatus.FAILED))
                .refundedCount(paymentRepository.countByStatus(PaymentStatus.REFUNDED))
                .totalCollected(paymentRepository.sumAmountByStatus(PaymentStatus.COMPLETED))
                .needsRefund(refundRepository.findByRefundedAtIsNullOrderByCreatedAtDesc().stream()
                        .map(PaymentServiceImpl::describeRefund)
                        .toList())
                .build();
    }

    /** Un cobro por devolver, con el concepto de su pago y los datos del cobro (no los del último intento). */
    private static PaymentStatusDto describeRefund(PaymentRefund refund) {
        PaymentStatusDto concept = PaymentReconciler.describe(refund.getPayment()).status();
        return PaymentStatusDto.builder()
                .paymentId(concept.getPaymentId())
                .purpose(concept.getPurpose())
                .reservationId(concept.getReservationId())
                .roomId(concept.getRoomId())
                .concept(concept.getConcept())
                .status(PaymentStatus.FAILED)
                .statusDetail(refund.getReason())
                .amount(refund.getAmount())
                .currency(refund.getCurrency())
                .paymentMethod(refund.getPaymentMethod())
                .providerPaymentId(refund.getProviderPaymentId())
                .paidAt(refund.getChargedAt())
                .build();
    }

    private CheckoutResponseDto checkout(Payment payment, Item item, User buyer) {
        String base = trimTrailingSlash(properties.backUrlBase());
        String returnUrl = base + RETURN_PATH;
        boolean https = properties.isHttps(base);
        OffsetDateTime now = OffsetDateTime.now(LIMA);
        String validUntil = MP_DATE.format(now.plus(CHECKOUT_VALIDITY));

        PreferenceRequest request = new PreferenceRequest(
                List.of(item),
                payment.getExternalReference(),
                new BackUrls(returnUrl, returnUrl, returnUrl),
                https ? "approved" : null, // Mercado Pago rechaza auto_return sin HTTPS
                properties.isHttps(properties.webhookUrl()) ? properties.webhookUrl() : null,
                properties.statementDescriptor(),
                Map.of("purpose", payment.getPurpose().name()),
                payer(buyer),
                true, MP_DATE.format(now), validUntil,
                validUntil);

        PreferenceResponse preference = mercadoPago.createPreference(request,
                payment.getExternalReference() + "-" + UUID.randomUUID());

        payment.setPreferenceId(preference.id());
        if (payment.getStatus() == PaymentStatus.FAILED) {
            payment.setStatus(PaymentStatus.PENDING); // nuevo intento tras un rechazo
        }
        Payment saved = paymentRepository.save(payment);

        String checkoutUrl = preference.initPoint() != null ? preference.initPoint() : preference.sandboxInitPoint();
        log.info("Checkout Pro creado para {} ({} {}).", saved.getExternalReference(), saved.getAmount(), saved.getCurrency());
        return CheckoutResponseDto.builder()
                .paymentId(saved.getId())
                .purpose(saved.getPurpose())
                .preferenceId(preference.id())
                .checkoutUrl(checkoutUrl)
                .amount(saved.getAmount())
                .currency(saved.getCurrency())
                .build();
    }

    /**
     * Comprador para Mercado Pago. El correo solo se envía con una cuenta real confirmada: en modo de prueba
     * el comprador entra con un usuario de prueba y un correo real haría fallar el checkout.
     */
    private Payer payer(User buyer) {
        String email = account.isConfirmedLiveAccount() ? buyer.getEmail() : null;
        return new Payer(buyer.getFirstName(), buyer.getLastName(), email);
    }

    private static void ensureNotPaid(Payment payment, String message) {
        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            throw new ConflictException(message);
        }
    }

    /** Los ids de pago de Mercado Pago son numéricos; evita usar el valor en la URL si no lo es. */
    private static String requireNumericId(String id) {
        if (id == null || !id.matches("\\d{1,20}")) {
            throw new BadRequestException("Identificador de pago no válido.");
        }
        return id;
    }

    private static String trimTrailingSlash(String url) {
        return url == null ? "" : url.replaceAll("/+$", "");
    }
}
