package com.payflow.payment.client;

import com.payflow.payment.config.RazorpayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class RazorpayWebhookSignatureVerifierTest {

    private static final String WEBHOOK_SECRET = "webhook_test_secret";

    private RazorpayWebhookSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        RazorpayProperties properties = new RazorpayProperties(
                "test_key_id",
                "test_key_secret",
                "https://api.razorpay.com/v1",
                WEBHOOK_SECRET
        );

        verifier = new RazorpayWebhookSignatureVerifier(properties);
    }

    @Test
    void shouldVerifyValidWebhookSignature() throws Exception {
        String rawBody = "{\"event\":\"payment.captured\"}";
        String signature = generateSignature(rawBody, WEBHOOK_SECRET);

        assertTrue(verifier.verifySignature(rawBody, signature));
    }

    @Test
    void shouldRejectInvalidWebhookSignature() {
        String rawBody = "{\"event\":\"payment.captured\"}";

        assertFalse(verifier.verifySignature(rawBody, "invalid_signature"));
    }

    @Test
    void shouldRejectModifiedWebhookBody() throws Exception {
        String rawBody = "{\"event\":\"payment.captured\"}";
        String signature = generateSignature(rawBody, WEBHOOK_SECRET);

        assertFalse(verifier.verifySignature(
                "{\"event\":\"payment.failed\"}",
                signature
        ));
    }

    @Test
    void shouldRejectNullRawBody() {
        assertFalse(verifier.verifySignature(null, "abc123"));
    }

    @Test
    void shouldRejectBlankRawBody() {
        assertFalse(verifier.verifySignature(" ", "abc123"));
    }

    @Test
    void shouldRejectNullSignature() {
        assertFalse(verifier.verifySignature(
                "{\"event\":\"payment.captured\"}",
                null
        ));
    }

    @Test
    void shouldRejectBlankSignature() {
        assertFalse(verifier.verifySignature(
                "{\"event\":\"payment.captured\"}",
                " "
        ));
    }

    private String generateSignature(String payload, String secret)
            throws Exception {

        Mac mac = Mac.getInstance("HmacSHA256");

        mac.init(new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        ));

        byte[] signature = mac.doFinal(
                payload.getBytes(StandardCharsets.UTF_8)
        );

        return HexFormat.of().formatHex(signature);
    }
}