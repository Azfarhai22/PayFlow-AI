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
public class RazorpaySignatureVerifier {

    private final RazorpayProperties razorpayProperties;

    public RazorpaySignatureVerifier(RazorpayProperties razorpayProperties) {
        this.razorpayProperties = razorpayProperties;
    }

    public boolean verifySignature(
            String orderId,
            String paymentId,
            String signature
    ) {
        if (orderId == null || orderId.isBlank()
                || paymentId == null || paymentId.isBlank()
                || signature == null || signature.isBlank()) {
            return false;
        }

        try {
            String payload = orderId + "|" + paymentId;

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec secretKey = new SecretKeySpec(
                    razorpayProperties.keySecret()
                            .getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(secretKey);

            byte[] expectedSignature = mac.doFinal(
                    payload.getBytes(StandardCharsets.UTF_8)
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
                    "Unable to verify Razorpay signature",
                    exception
            );
        }
    }
}