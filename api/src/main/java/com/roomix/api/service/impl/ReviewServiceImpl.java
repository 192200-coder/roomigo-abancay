package com.roomix.api.service.impl;

import com.roomix.api.dto.request.ReviewRequestDto;
import com.roomix.api.dto.response.ReviewResponseDto;
import com.roomix.api.dto.response.AdminReviewDto;
import com.roomix.api.audit.AdminAudit;
import com.roomix.api.entity.enums.AdminActionType;
import com.roomix.api.entity.Reservation;
import com.roomix.api.entity.Review;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.enums.ReservationStatus;
import com.roomix.api.exception.BadRequestException;
import com.roomix.api.exception.ConflictException;
import com.roomix.api.exception.ResourceNotFoundException;
import com.roomix.api.exception.UnauthorizedException;
import com.roomix.api.mapper.ReviewMapper;
import com.roomix.api.repository.ReservationRepository;
import com.roomix.api.repository.ReviewRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.service.ReviewRules;
import com.roomix.api.service.ReviewService;
import com.roomix.api.event.DomainEvents;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final ReviewMapper reviewMapper;
    private final ApplicationEventPublisher events;
    private final AdminAudit audit;

    @Override
    @Transactional
    public ReviewResponseDto createReview(ReviewRequestDto request, String tenantEmail) {
        Reservation reservation = reservationRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada"));

        if (!reservation.getTenant().getEmail().equals(tenantEmail)) {
            throw new UnauthorizedException("Solo el inquilino de la reserva puede emitir una reseña");
        }

        if (reservation.getStatus() != ReservationStatus.COMPLETED && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BadRequestException("Solo se pueden calificar reservas confirmadas o concluidas");
        }

        if (!ReviewRules.stayAllowsReview(reservation, ReviewRules.today())) {
            throw new BadRequestException("Podrás calificar desde el inicio de tu estadía (" + reservation.getStartDate() + ")");
        }

        if (reviewRepository.existsByReservationId(reservation.getId())) {
            throw new ConflictException("Ya existe una reseña registrada para esta reserva");
        }

        Room room = reservation.getRoom();

        Review review = Review.builder()
                .room(room)
                .user(reservation.getTenant())
                .reservation(reservation)
                .rating(request.getRating())
                .comment(request.getComment().strip())
                .build();

        Review savedReview = reviewRepository.save(review);

        refreshRating(room);

        events.publishEvent(new DomainEvents.ReviewCreated(savedReview.getId()));
        return reviewMapper.toDto(savedReview);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponseDto> getReviewsByRoom(Long roomId) {
        // Las retiradas por el administrador no se muestran.
        return reviewRepository.findByRoomIdAndStatusOrderByCreatedAtDesc(roomId, ReviewRepository.PUBLISHED).stream()
                .map(reviewMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminReviewDto> getReviewsForModeration() {
        return reviewRepository.findAllForModeration().stream()
                .map(ReviewServiceImpl::toAdminDto)
                .toList();
    }

    @Override
    @Transactional
    public AdminReviewDto removeReview(Long reviewId, String reason, String adminEmail) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Opinión no encontrada"));
        if (ReviewRepository.REMOVED.equals(review.getStatus())) {
            return toAdminDto(review);
        }
        review.setStatus(ReviewRepository.REMOVED);
        reviewRepository.save(review);
        refreshRating(review.getRoom());

        String clean = reason == null || reason.isBlank() ? null : reason.strip();
        String comment = review.getComment() == null ? "" : review.getComment().strip();
        String quote = review.getRating() + "★" + (comment.isEmpty() ? "" : " «" + clip(comment, 120) + "»");
        audit.record(adminEmail, AdminActionType.REVIEW_DELETED, AdminAudit.REVIEW, review.getId(),
                "Opinión de " + authorName(review) + " en «" + review.getRoom().getTitle() + "»",
                clean == null ? quote : clean + " · " + quote);
        return toAdminDto(review);
    }

    /** Promedio y total de la ficha a partir de las opiniones publicadas. */
    private void refreshRating(Room room) {
        long published = reviewRepository.countByRoomIdAndStatus(room.getId(), ReviewRepository.PUBLISHED);
        Double average = reviewRepository.getAverageRatingByRoomId(room.getId());
        room.setAverageRating(published == 0 || average == null ? 0.0 : average);
        room.setTotalReviews((int) published);
        roomRepository.save(room);
    }

    private static AdminReviewDto toAdminDto(Review review) {
        return AdminReviewDto.builder()
                .id(review.getId())
                .roomId(review.getRoom().getId())
                .roomTitle(review.getRoom().getTitle())
                .authorName(authorName(review))
                .authorEmail(review.getUser() != null ? review.getUser().getEmail() : null)
                .rating(review.getRating())
                .comment(review.getComment())
                .status(review.getStatus())
                .createdAt(review.getCreatedAt())
                .build();
    }

    private static String authorName(Review review) {
        if (review.getUser() == null) return "Anónimo";
        String name = ((review.getUser().getFirstName() == null ? "" : review.getUser().getFirstName()) + " "
                + (review.getUser().getLastName() == null ? "" : review.getUser().getLastName())).strip();
        return name.isEmpty() ? review.getUser().getEmail() : name;
    }

    private static String clip(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}