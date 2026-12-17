package com.payflow.payment.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class ServiceTokenServiceTest {

    private ServiceTokenService serviceTokenService;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        serviceTokenService = new ServiceTokenService();

        String secret = java.util.Base64.getEncoder()
                .encodeToString(new byte[32]);

        ReflectionTestUtils.setField(
                serviceTokenService,
                "secretKey",
                secret
        );

        signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(secret)
        );
    }

    @Test
    void generateWalletDebitToken_shouldContainCorrectClaims() {
        String token = serviceTokenService.generateWalletDebitToken(
                101L,
                "PAY-123",
                new BigDecimal("100.00"),
                "INR"
        );

        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals("payment-service", claims.getIssuer());
        assertEquals("payment-service", claims.getSubject());
        assertTrue(claims.getAudience().contains("wallet-service"));
        assertEquals("service", claims.get("tokenType", String.class));
        assertEquals("payment-service", claims.get("serviceName", String.class));
        assertEquals("wallet:debit", claims.get("scope", String.class));
        assertEquals(101, claims.get("userId", Integer.class));
        assertEquals("PAY-123", claims.get("paymentReference", String.class));
        assertEquals("100.00", claims.get("amount", String.class));
        assertEquals("INR", claims.get("currency", String.class));
    }

    @Test
    void generateWalletDebitToken_shouldExpireWithinSixtySeconds() {
        String token = serviceTokenService.generateWalletDebitToken(
                101L,
                "PAY-123",
                new BigDecimal("100.00"),
                "INR"
        );

        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        long remainingSeconds =
                (claims.getExpiration().getTime() - new Date().getTime()) / 1000;

        assertTrue(remainingSeconds > 0);
        assertTrue(remainingSeconds <= 60);
    }

    @Test
    void generateWalletDebitToken_shouldRejectInvalidUserId() {
        assertThrows(IllegalArgumentException.class, () ->
                serviceTokenService.generateWalletDebitToken(
                        0L, "PAY-123", new BigDecimal("100.00"), "INR"
                )
        );
    }

    @Test
    void generateWalletDebitToken_shouldRejectNegativeUserId() {
        assertThrows(IllegalArgumentException.class, () ->
                serviceTokenService.generateWalletDebitToken(
                        -101L,
                        "PAY-123",
                        new BigDecimal("100.00"),
                        "INR"
                )
        );
    }

    @Test
    void generateWalletDebitToken_shouldRejectNullInputs() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> serviceTokenService.generateWalletDebitToken(
                                null, "PAY-123",
                                new BigDecimal("100.00"), "INR")),

                () -> assertThrows(IllegalArgumentException.class,
                        () -> serviceTokenService.generateWalletDebitToken(
                                101L, null,
                                new BigDecimal("100.00"), "INR")),

                () -> assertThrows(IllegalArgumentException.class,
                        () -> serviceTokenService.generateWalletDebitToken(
                                101L, "PAY-123", null, "INR")),

                () -> assertThrows(IllegalArgumentException.class,
                        () -> serviceTokenService.generateWalletDebitToken(
                                101L, "PAY-123",
                                new BigDecimal("100.00"), null))
        );
    }

    @Test
    void generateWalletDebitToken_shouldRejectInvalidPaymentReference() {
        assertThrows(IllegalArgumentException.class, () ->
                serviceTokenService.generateWalletDebitToken(
                        101L, " ", new BigDecimal("100.00"), "INR"
                )
        );
    }

    @Test
    void generateWalletDebitToken_shouldRejectInvalidAmount() {
        assertThrows(IllegalArgumentException.class, () ->
                serviceTokenService.generateWalletDebitToken(
                        101L, "PAY-123", BigDecimal.ZERO, "INR"
                )
        );
    }

    @Test
    void generateWalletDebitToken_shouldRejectInvalidCurrency() {
        assertThrows(IllegalArgumentException.class, () ->
                serviceTokenService.generateWalletDebitToken(
                        101L, "PAY-123", new BigDecimal("100.00"), "inr"
                )
        );
    }
}