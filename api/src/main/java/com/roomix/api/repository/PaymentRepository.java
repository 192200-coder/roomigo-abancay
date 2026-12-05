package com.roomix.api.repository;

import com.roomix.api.entity.Payment;
import com.roomix.api.entity.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByReservationId(Long reservationId);

    Optional<Payment> findByRoomId(Long roomId);

    Optional<Payment> findByExternalReference(String externalReference);

    long countByStatus(PaymentStatus status);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.status = :status")
    BigDecimal sumAmountByStatus(@Param("status") PaymentStatus status);

    /** Pagos con un detalle dado (p. ej. cobros pendientes de reembolso), del más reciente al más antiguo. */
    List<Payment> findByStatusDetailInOrderByUpdatedAtDesc(Collection<String> details);

    /**
     * Bloquea la fila mientras se concilia: el webhook y la vuelta del comprador pueden
     * llegar a la vez y no deben aplicar los efectos del pago dos veces.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.externalReference = :ref")
    Optional<Payment> findByExternalReferenceForUpdate(@Param("ref") String externalReference);
}
