package com.roomix.api.repository;

import com.roomix.api.entity.PaymentRefund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, Long> {

    Optional<PaymentRefund> findByProviderPaymentId(String providerPaymentId);

    /** Cobros que todavía hay que devolver, del más reciente al más antiguo. */
    List<PaymentRefund> findByRefundedAtIsNullOrderByCreatedAtDesc();
}
