package com.roomix.api.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

/** Cambio de la tarifa de publicación desde el panel del administrador. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublicationFeeRequestDto {

    @NotNull(message = "Indica el precio por publicación")
    @DecimalMin(value = "0.00", message = "El precio no puede ser negativo")
    @DecimalMax(value = "500.00", message = "El precio por publicación no puede superar S/ 500")
    @Digits(integer = 3, fraction = 2, message = "Usa como máximo dos decimales")
    private BigDecimal publicationFee;

    @NotNull(message = "Indica si la primera publicación es gratis")
    private Boolean firstPublicationFree;

    @NotNull(message = "Indica si se exige el pago para aprobar")
    private Boolean approveRequiresPayment;
}
