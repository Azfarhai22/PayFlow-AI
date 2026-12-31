package com.payflow.payment.repository;

import com.payflow.payment.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPaymentReference(String paymentReference);

    Optional<Payment> findByProviderReference(String providerReference);

    List<Payment> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Lock(LockModeType.OPTIMISTIC)
    Optional<Payment> findWithOptimisticLockByPaymentReference(
            String paymentReference
    );

    @Lock(LockModeType.OPTIMISTIC)
    Optional<Payment> findWithOptimisticLockByProviderReference(
            String providerReference
    );

    @Query(value = """
            SELECT payment_reference
            FROM payments
            WHERE (status = 'PROCESSING'
                   OR (status = 'REQUIRES_RECONCILIATION' AND payment_method = 'UPI'))
              AND (next_recovery_at IS NULL OR next_recovery_at <= :now)
              AND (recovery_lease_until IS NULL OR recovery_lease_until < :now)
            ORDER BY next_recovery_at NULLS FIRST
            LIMIT 50
            """, nativeQuery = true)
    List<String> findRecoveryCandidates(
            @Param("now") LocalDateTime now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE payments
            SET recovery_lease_owner = :owner,
                recovery_lease_until = :leaseUntil,
                version = version + 1
            WHERE payment_reference = :paymentReference
              AND (status = 'PROCESSING'
                   OR (status = 'REQUIRES_RECONCILIATION' AND payment_method = 'UPI'))
              AND (next_recovery_at IS NULL OR next_recovery_at <= :now)
              AND (recovery_lease_until IS NULL OR recovery_lease_until < :now)
            """, nativeQuery = true)
    int claimForRecovery(
            @Param("paymentReference") String paymentReference,
            @Param("owner") String owner,
            @Param("now") LocalDateTime now,
            @Param("leaseUntil") LocalDateTime leaseUntil
    );
}