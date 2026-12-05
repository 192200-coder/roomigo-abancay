package com.roomix.api.dto.response;

import lombok.*;

import java.math.BigDecimal;

/** Cuánto pagará el usuario por su próxima publicación, para avisarle antes de publicar. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicationFeeQuoteDto {

    /** Precio vigente por publicación. */
    private BigDecimal publicationFee;
    private boolean firstPublicationFree;
    /** La próxima publicación de este usuario no paga tarifa. */
    private boolean nextPublicationFree;
    /** Lo que pagará por la próxima publicación (0 si es gratis). */
    private BigDecimal nextPublicationAmount;
}
