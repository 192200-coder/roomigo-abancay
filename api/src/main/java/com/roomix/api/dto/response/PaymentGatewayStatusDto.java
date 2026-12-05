package com.roomix.api.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Estado de la pasarela de pagos para el panel del administrador: a qué cuenta de Mercado Pago cobra
 * RoomiGo, con qué medios, a dónde vuelve el comprador y qué cobros requieren atención.
 * No incluye el access token ni la clave del webhook.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentGatewayStatusDto {

    /** Hay access token: los pagos están habilitados. */
    private boolean configured;
    /** true: cuenta de prueba; false: cuenta real; null: no se pudo consultar a Mercado Pago. */
    private Boolean testAccount;
    private String accountNickname;
    /** Sitio de Mercado Pago (MPE = Perú). */
    private String siteId;

    /** URL del frontend a la que vuelve el comprador. */
    private String returnUrl;
    /** Mercado Pago devuelve al comprador sin que pulse «Volver al sitio» (requiere HTTPS). */
    private boolean autoReturnEnabled;
    private String webhookUrl;
    /** El webhook es HTTPS y se envía en cada pago. */
    private boolean webhookEnabled;
    /** Hay clave para validar la firma x-signature. */
    private boolean webhookSecretConfigured;

    private List<Method> paymentMethods;

    private long completedCount;
    private long pendingCount;
    private long failedCount;
    private long refundedCount;
    /** Suma de los pagos acreditados (PEN). */
    private BigDecimal totalCollected;

    /**
     * Cobros hechos en Mercado Pago que RoomiGo no aplicó y hay que reembolsar: uno por cobro (pueden ser varios
     * del mismo pago). statusDetail = motivo, providerPaymentId y amount = los del cobro a devolver.
     */
    private List<PaymentStatusDto> needsRefund;

    @Getter
    @AllArgsConstructor
    public static class Method {
        private String id;
        private String name;
        /** credit_card, debit_card, prepaid_card, atm, ticket... */
        private String type;
    }
}
