package com.payflow.wallet.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyRecordRepository repository
            , ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }


    public String generateRequestHash(
            String operation,
            Long userId,
            BigDecimal amount,
            String currency
    ) {
        String normalizedAmount = amount.stripTrailingZeros().toPlainString();

        String requestData = operation + ":" + userId + ":"
                + normalizedAmount + ":" + currency;

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(requestData.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
        }
    }


    @Transactional
    public boolean registerRequest(
            Long userId,
            String idempotencyKey,
            String requestHash
    ) {
        return repository.insertIfAbsent(
                userId,
                idempotencyKey,
                requestHash
        ) == 1;
    }

    @Transactional
    public <T> T executeIdempotently(
            Long userId,
            String idempotencyKey,
            String requestHash,
            java.util.function.Supplier<T> operation,
            Class<T> responseType

    ) {
        boolean isNewRequest = registerRequest(
                userId,
                idempotencyKey,
                requestHash
        );
        if (!isNewRequest) {
            IdempotencyRecord existingRecord = repository
                    .findByUserIdAndIdempotencyKey(userId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException(
                            "Idempotency record not found"
                    ));

            if (!existingRecord.getRequestHash().equals(requestHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key already used with a different request"
                );
            }

            if (existingRecord.getResponseBody() == null) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Request is still being processed"
                );
            }

            try {
                return objectMapper.readValue(
                        existingRecord.getResponseBody(),
                        responseType
                );
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Unable to read stored response",
                        exception
                );
            }
        }

        T response = operation.get();

        IdempotencyRecord record = repository
                .findByUserIdAndIdempotencyKey(userId, idempotencyKey)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency record not found"
                ));

        try {
            record.setResponseBody(objectMapper.writeValueAsString(response));
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to store response",
                    exception
            );
        }

        repository.save(record);

        return response;

    }
}