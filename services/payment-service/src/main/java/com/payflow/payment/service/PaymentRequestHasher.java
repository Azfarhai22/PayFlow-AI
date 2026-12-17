package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class PaymentRequestHasher {

    public String hash(PaymentRequest request) {
        String canonicalRequest =
                encode(request.amount().stripTrailingZeros().toPlainString()) +
                encode(request.currency()) +
                encode(request.description()) +
                encode(request.paymentMethod().name());

        return sha256(canonicalRequest);
    }

    /**
     * Supports idempotent retries for records created before payment methods
     * were added to the canonical request.
     */
    public String hashLegacy(PaymentRequest request) {
        String canonicalRequest =
                encode(request.amount().stripTrailingZeros().toPlainString()) +
                encode(request.currency()) +
                encode(request.description());

        return sha256(canonicalRequest);
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", exception);
        }
    }

    private String encode(String value) {
        if (value == null) {
            return "-1:";
        }
        return value.length() + ":" + value;
    }
}
