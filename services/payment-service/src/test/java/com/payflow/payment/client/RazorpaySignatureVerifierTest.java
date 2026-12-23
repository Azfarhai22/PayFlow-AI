package com.payflow.payment.client;

import com.payflow.payment.config.RazorpayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class RazorpaySignatureVerifierTest {
    private static final String KEY_ID = "test_key_id";
    private static final String KEY_SECRET = "test_secret";

    private RazorpaySignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        RazorpayProperties properties = new RazorpayProperties(
                KEY_ID,
                KEY_SECRET,
                "https://api.razorpay.com/v1",
                "webhook_test_secret"
        );

        verifier = new RazorpaySignatureVerifier(properties);
    }

    @Test
    void shouldVerifyValidSignature() throws Exception {
        String signature = generateSignature(
                "order_123",
                "pay_123"
        );

        assertTrue(verifier.verifySignature(
                "order_123",
                "pay_123",
                signature
        ));
    }

    @Test
    void shouldRejectInvalidSignature() {
        assertFalse(verifier.verifySignature(
                "order_123",
                "pay_123",
                "invalid_signature"
        ));
    }

    @Test
    void shouldRejectSignatureForDifferentOrderId() throws Exception {
        String signature = generateSignature(
                "order_123",
                "pay_123"
        );

        assertFalse(verifier.verifySignature(
                "wrong_order",
                "pay_123",
                signature
        ));
    }

    @Test
    void shouldRejectSignatureForDifferentPaymentId() throws Exception {
        String signature = generateSignature(
                "order_123",
                "pay_123"
        );

        assertFalse(verifier.verifySignature(
                "order_123",
                "wrong_payment",
                signature
        ));
    }

    @Test
    void shouldRejectBlankOrderId() {
        assertFalse(verifier.verifySignature(
                " ",
                "pay_123",
                "signature"
        ));
    }

    @Test
    void shouldRejectBlankPaymentId() {
        assertFalse(verifier.verifySignature(
                "order_123",
                " ",
                "signature"
        ));
    }

    @Test
    void shouldRejectBlankSignature() {
        assertFalse(verifier.verifySignature(
                "order_123",
                "pay_123",
                " "
        ));
    }

    @Test
    void shouldRejectMalformedHexSignature() {
        assertFalse(verifier.verifySignature(
                "order_123",
                "pay_123",
                "not-valid-hex"
        ));
    }

    private String generateSignature(
            String orderId,
            String paymentId
    ) throws Exception {

        String payload = orderId + "|" + paymentId;

        Mac mac = Mac.getInstance("HmacSHA256");

        mac.init(new SecretKeySpec(
                KEY_SECRET.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        ));

        byte[] signature = mac.doFinal(
                payload.getBytes(StandardCharsets.UTF_8)
        );

        return HexFormat.of().formatHex(signature);
    }
}