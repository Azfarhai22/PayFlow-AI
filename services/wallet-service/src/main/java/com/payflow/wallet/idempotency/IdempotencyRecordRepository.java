package com.payflow.wallet.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {


    Optional<IdempotencyRecord> findByUserIdAndIdempotencyKey(
            Long userId,
            String idempotencyKey
    );

    @Modifying
    @Query(value = """
        INSERT INTO idempotency_records
        (user_id, idempotency_key, request_hash, response_body, created_at)
        VALUES (:userId, :idempotencyKey, :requestHash, NULL, CURRENT_TIMESTAMP)
        ON CONFLICT (user_id, idempotency_key) DO NOTHING

""", nativeQuery = true)
    int insertIfAbsent(
            @Param("userId") Long userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("requestHash") String requestHash
    );

}
