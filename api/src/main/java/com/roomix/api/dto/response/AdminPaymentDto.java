package com.roomix.api.dto.response;

import com.roomix.api.entity.enums.PaymentPurpose;
import com.roomix.api.entity.enums.PaymentStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Un cobro en el historial del administrador: el concepto (reserva o publicación), quién paga, el último estado
 * informado por Mercado Pago y los cobros de ese concepto que hubo que devolver.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPaymentDto {
    private Long paymentId;
    private PaymentPurpose purpose;
    private String concept;
    /** null si la publicación se eliminó (V13). */
    private Long roomId;
    private Long reservationId;
    /** Inquilino (reserva) o propietario (publicación); null si la publicación se eliminó. */
    private String payerName;
    private String payerEmail;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private String statusDetail;
    private String paymentMethod;
    /** Número de operación en Mercado Pago del último intento. */
    private String providerPaymentId;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
    private List<Refund> refunds;

    /** Cobro de este concepto que RoomiGo no aplicó y había que devolver. */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Refund {
        private String providerPaymentId;
        private BigDecimal amount;
        private String reason;
        private LocalDateTime chargedAt;
        /** null mientras siga pendiente de devolución. */
        private LocalDateTime refundedAt;
    }
}
