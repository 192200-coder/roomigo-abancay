package com.roomix.api.repository;

import com.roomix.api.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    /** Estado de una opinión visible en la ficha. */
    String PUBLISHED = "PUBLISHED";
    /** Retirada por el administrador: no se muestra ni cuenta, pero sigue ocupando su reserva (no se repite). */
    String REMOVED = "REMOVED";

    List<Review> findByRoomId(Long roomId);
    List<Review> findByRoomIdAndStatusOrderByCreatedAtDesc(Long roomId, String status);
    long countByRoomIdAndStatus(Long roomId, String status);

    /** Todas, para la moderación del administrador (con cuarto y autor en la misma consulta). */
    @Query("SELECT r FROM Review r JOIN FETCH r.room JOIN FETCH r.user ORDER BY r.createdAt DESC, r.id DESC")
    List<Review> findAllForModeration();
    Page<Review> findByRoomIdAndStatus(Long roomId, String status, Pageable pageable);
    boolean existsByReservationId(Long reservationId);
    List<Review> findByReservationIdIn(java.util.Collection<Long> reservationIds);

    @Query("SELECT COALESCE(AVG(r.rating), 0.0) FROM Review r WHERE r.room.id = :roomId AND r.status = 'PUBLISHED'")
    Double getAverageRatingByRoomId(@Param("roomId") Long roomId);
}