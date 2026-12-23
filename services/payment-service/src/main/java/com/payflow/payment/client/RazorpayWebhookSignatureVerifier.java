package com.payflow.payment.client;

import com.payflow.payment.config.RazorpayProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

@Component
public class RazorpayWebhookSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final RazorpayProperties razorpayProperties;

    public RazorpayWebhookSignatureVerifier(
            RazorpayProperties razorpayProperties
    ) {
        this.razorpayProperties = razorpayProperties;
    }

    public boolean verifySignature(String rawBody, String signature) {

        if (rawBody == null || rawBody.isBlank()
                || signature == null || signature.isBlank()) {
            return false;
        }

        String webhookSecret = razorpayProperties.webhookSecret();

        if (webhookSecret == null || webhookSecret.isBlank()) {
            return false;
        }

        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);

            SecretKeySpec secretKey = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    HMAC_SHA256
            );

            mac.init(secretKey);

            byte[] expectedSignature = mac.doFinal(
                    rawBody.getBytes(StandardCharsets.UTF_8)
            );

            byte[] receivedSignature;

            try {
                receivedSignature = HexFormat.of().parseHex(signature);
            } catch (IllegalArgumentException exception) {
                return false;
            }

            return MessageDigest.isEqual(
                    expectedSignature,
                    receivedSignature
            );

        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Unable to verify Razorpay webhook signature",
                    exception
            );
        }
    }
}