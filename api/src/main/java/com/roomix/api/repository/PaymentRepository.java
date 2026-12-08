package com.roomix.api.repository;

import com.roomix.api.entity.Payment;
import com.roomix.api.entity.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByReservationId(Long reservationId);

    Optional<Payment> findByRoomId(Long roomId);

    Optional<Payment> findByExternalReference(String externalReference);

    long countByStatus(PaymentStatus status);

    /** Historial del administrador: los cobros más recientes con su reserva o cuarto y quién paga. */
    @Query("select p from Payment p"
            + " left join fetch p.room r left join fetch r.property rp left join fetch rp.owner"
            + " left join fetch p.reservation res left join fetch res.tenant"
            + " left join fetch res.room rr left join fetch rr.property rrp left join fetch rrp.owner"
            + " order by p.createdAt desc, p.id desc")
    List<Payment> findRecent(Pageable page);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = :status")
    BigDecimal sumAmountByStatus(@Param("status") PaymentStatus status);

    /**
     * Bloquea la fila mientras se concilia: el webhook y la vuelta del comprador pueden
     * llegar a la vez y no deben aplicar los efectos del pago dos veces.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.externalReference = :ref")
    Optional<Payment> findByExternalReferenceForUpdate(@Param("ref") String externalReference);
}
