package com.roomix.api.service;

import com.roomix.api.dto.response.AdminReviewDto;

import com.roomix.api.dto.request.ReviewRequestDto;
import com.roomix.api.dto.response.ReviewResponseDto;

import java.util.List;

public interface ReviewService {
    ReviewResponseDto createReview(ReviewRequestDto request, String tenantEmail);
    List<ReviewResponseDto> getReviewsByRoom(Long roomId);

    /** Todas las opiniones (publicadas y retiradas), de la más reciente a la más antigua. */
    List<AdminReviewDto> getReviewsForModeration();

    /**
     * Retira una opinión: deja de verse y de contar en el promedio. No se borra de la base para que el inquilino no
     * pueda volver a publicarla con la misma reserva. Queda en la bitácora.
     */
    AdminReviewDto removeReview(Long reviewId, String reason, String adminEmail);
}