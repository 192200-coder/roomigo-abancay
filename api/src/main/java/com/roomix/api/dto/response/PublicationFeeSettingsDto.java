package com.roomix.api.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Tarifa de publicación vigente, para el panel del administrador. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicationFeeSettingsDto {

    /** Precio por publicación en soles (0 = gratis para todos). */
    private BigDecimal publicationFee;
    private boolean firstPublicationFree;
    /** Solo se aprueban publicaciones con la tarifa pagada. Apagado mientras RoomiGo está en pruebas. */
    private boolean approveRequiresPayment;
    /** Monto mínimo que se puede cobrar por Mercado Pago; entre 0 y este valor no se acepta. */
    private BigDecimal minimumCharge;
    /** Publicaciones que todavía deben la tarifa (cambian de precio si este cambia). */
    private long unpaidPublications;
    private LocalDateTime updatedAt;
    private String updatedBy;
}
