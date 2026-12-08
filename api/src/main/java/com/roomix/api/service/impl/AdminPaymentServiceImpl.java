package com.roomix.api.service.impl;

import com.roomix.api.audit.AdminAudit;
import com.roomix.api.dto.response.AdminPaymentDto;
import com.roomix.api.dto.response.PaymentStatusDto;
import com.roomix.api.entity.Payment;
import com.roomix.api.entity.PaymentRefund;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.AdminActionType;
import com.roomix.api.entity.enums.PaymentPurpose;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.payment.PaymentReconciler;
import com.roomix.api.repository.PaymentRefundRepository;
import com.roomix.api.repository.PaymentRepository;
import com.roomix.api.service.AdminPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminPaymentServiceImpl implements AdminPaymentService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int MAX_LIMIT = 500;

    private final PaymentRepository paymentRepository;
    private final PaymentRefundRepository refundRepository;
    private final AdminAudit audit;

    @Override
    @Transactional(readOnly = true)
    public List<AdminPaymentDto> paymentHistory(int limit) {
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<Payment> payments = paymentRepository.findRecent(PageRequest.of(0, size));
        if (payments.isEmpty()) return List.of();
        Map<Long, List<PaymentRefund>> refunds = refundRepository
                .findByPaymentIdIn(payments.stream().map(Payment::getId).toList()).stream()
                .collect(Collectors.groupingBy(r -> r.getPayment().getId()));
        return payments.stream().map(p -> toDto(p, refunds.getOrDefault(p.getId(), List.of()))).toList();
    }

    @Override
    @Transactional
    public void markRefundReturned(String providerPaymentId, String adminEmail) {
        PaymentRefund refund = refundRepository.findByProviderPaymentId(providerPaymentId)
                .orElseThrow(() -> new ResourceNotFoundException("No hay un cobro por reembolsar con el N.° " + providerPaymentId + "."));
        if (refund.getRefundedAt() != null) {
            throw new ConflictException("Este cobro ya figura como devuelto.");
        }
        refund.setRefundedAt(LocalDateTime.now(LIMA));
        refundRepository.save(refund);

        Payment payment = refund.getPayment();
        String concept = PaymentReconciler.describe(payment).status().getConcept();
        audit.record(adminEmail, AdminActionType.REFUND_MARKED, AdminAudit.PAYMENT, payment.getId(), concept,
                "N.° " + refund.getProviderPaymentId() + " · " + refund.getCurrency() + " "
                        + refund.getAmount().toPlainString() + " · " + refund.getReason());
    }

    private static AdminPaymentDto toDto(Payment payment, List<PaymentRefund> refunds) {
        PaymentStatusDto described = PaymentReconciler.describe(payment).status();
        User payer = payer(payment);
        return AdminPaymentDto.builder()
                .paymentId(payment.getId())
                .purpose(payment.getPurpose())
                .concept(described.getConcept())
                .roomId(described.getRoomId())
                .reservationId(described.getReservationId())
                .payerName(payer == null ? null : (payer.getFirstName() + " " + payer.getLastName()).strip())
                .payerEmail(payer == null ? null : payer.getEmail())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .status(payment.getStatus())
                .statusDetail(payment.getStatusDetail())
                .paymentMethod(payment.getPaymentMethod())
                .providerPaymentId(payment.getProviderPaymentId())
                .paidAt(payment.getPaidAt())
                .createdAt(payment.getCreatedAt())
                .refunds(refunds.stream()
                        .sorted(Comparator.comparing(PaymentRefund::getId))
                        .map(r -> AdminPaymentDto.Refund.builder()
                                .providerPaymentId(r.getProviderPaymentId())
                                .amount(r.getAmount())
                                .reason(r.getReason())
                                .chargedAt(r.getChargedAt())
                                .refundedAt(r.getRefundedAt())
                                .build())
                        .toList())
                .build();
    }

    /** Inquilino de la reserva o propietario de la publicación; null si la publicación se eliminó. */
    private static User payer(Payment payment) {
        if (PaymentReconciler.isOrphan(payment)) return null;
        return payment.getPurpose() == PaymentPurpose.BOOKING
                ? payment.getReservation().getTenant()
                : payment.getRoom().getProperty().getOwner();
    }
}
