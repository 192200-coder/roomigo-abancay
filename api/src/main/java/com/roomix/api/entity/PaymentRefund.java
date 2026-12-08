package com.roomix.api.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Cobro hecho en Mercado Pago que RoomiGo no aplicó y hay que devolver (monto distinto, reserva ya no vigente o
 * cobro duplicado). Hay uno por cobro: varios cobros del mismo concepto no se tapan entre sí. Sale de la lista
 * de pendientes cuando Mercado Pago avisa que se devolvió.
 */
@Entity
@Table(name = "payment_refunds")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRefund {

    /** Mercado Pago cobró un monto distinto al esperado. */
    public static final String REASON_AMOUNT_MISMATCH = "monto_no_coincide";
    /** Mercado Pago cobró una reserva que ya no estaba aprobada (cancelada o rechazada). */
    public static final String REASON_BOOKING_NOT_ACTIVE = "reserva_no_vigente";
    /** Otro cobro aprobado de un concepto que ya estaba pagado (o reembolsado). */
    public static final String REASON_DUPLICATE = "cobro_duplicado";
    /** Cobro de una publicación que ya no tenía costo (quedó gratis mientras el propietario pagaba). */
    public static final String REASON_PUBLICATION_FREE = "publicacion_sin_costo";
    /** Mercado Pago cobró una publicación que el propietario ya había eliminado (V13). */
    public static final String REASON_PUBLICATION_DELETED = "publicacion_eliminada";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Concepto (reserva o publicación) al que se cobró. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    /** Id del cobro en Mercado Pago: es el que hay que devolver. */
    @Column(name = "provider_payment_id", nullable = false, unique = true, length = 40)
    private String providerPaymentId;

    /** Monto cobrado por Mercado Pago (puede no coincidir con el del concepto). */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(length = 3, nullable = false)
    private String currency;

    @Column(name = "payment_method", length = 40)
    private String paymentMethod;

    @Column(nullable = false, length = 40)
    private String reason;

    @Column(name = "charged_at")
    private LocalDateTime chargedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** Cuando Mercado Pago informó la devolución; null mientras siga pendiente. */
    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;
}
