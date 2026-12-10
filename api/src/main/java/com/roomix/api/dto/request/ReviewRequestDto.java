package com.roomix.api.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.roomix.api.service.ReviewRules;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewRequestDto {

    @NotNull(message = "El ID de la reserva es obligatorio")
    private Long bookingId;

    @NotNull(message = "La puntuación es obligatoria")
    @Min(value = 1, message = "La puntuación mínima es 1")
    @Max(value = 5, message = "La puntuación máxima es 5")
    private Integer rating;

    @NotBlank(message = "Escribe tu opinión sobre la estadía")
    @Size(max = ReviewRules.MAX_COMMENT, message = "La opinión admite hasta 1000 caracteres")
    private String comment;
}
