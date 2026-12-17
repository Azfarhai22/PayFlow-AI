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
        String amount = request.amount()
                .stripTrailingZeros()
                .toPlainString();

        String currency = request.currency();
        String description = request.description();
        String paymentMethod = request.paymentMethod().name();

        String canonicalRequest =
                encode(amount) +
                encode(currency) +
                encode(description) +
                encode(paymentMethod);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    canonicalRequest.getBytes(StandardCharsets.UTF_8)
            );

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
