package com.payflow.payment.repository;

import com.payflow.payment.entity.PaymentIdempotency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentIdempotencyRepository extends JpaRepository<PaymentIdempotency,Long> {

    Optional<PaymentIdempotency> findByUserIdAndIdempotencyKey(
            Long userId,
            String idempotencyKey
    );

    @Modifying
    @Query(value = """
        INSERT INTO payment_idempotency
            (user_id, idempotency_key, request_hash, payment_reference, created_at)
        VALUES (:userId, :idempotencyKey, :requestHash, :paymentReference, CURRENT_TIMESTAMP)
        ON CONFLICT (user_id, idempotency_key) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
            @Param("userId") Long userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("requestHash") String requestHash,
            @Param("paymentReference") String paymentReference
    );
}
