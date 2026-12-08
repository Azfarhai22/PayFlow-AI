package com.payflow.payment.repository;

import com.payflow.payment.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPaymentReference(String paymentReference);

    List<Payment> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Lock(LockModeType.OPTIMISTIC)
    Optional<Payment> findWithOptimisticLockByPaymentReference(
            String paymentReference
    );

}
