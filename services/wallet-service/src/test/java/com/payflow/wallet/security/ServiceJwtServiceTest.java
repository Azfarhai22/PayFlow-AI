package com.payflow.wallet.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ServiceJwtServiceTest {

    private ServiceJwtService serviceJwtService;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        serviceJwtService = new ServiceJwtService();

        String secret = java.util.Base64.getEncoder()
                .encodeToString(new byte[32]);

        ReflectionTestUtils.setField(
                serviceJwtService,
                "secretKey",
                secret
        );

        signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(secret)
        );
    }

    private Map<String, Object> validClaims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("tokenType", "service");
        claims.put("serviceName", "payment-service");
        claims.put("scope", "wallet:debit");
        claims.put("userId", 101L);
        claims.put("paymentReference", "PAY-123");
        claims.put("amount", "100.00");
        claims.put("currency", "INR");
        return claims;
    }

    private String createToken(
            String issuer,
            String audience,
            Map<String, Object> claims,
            SecretKey key,
            Date expiration
    ) {
        var builder = Jwts.builder()
                .issuer(issuer)
                .subject("payment-service")
                .audience()
                .add(audience)
                .and();

        claims.forEach(builder::claim);

        return builder
                .issuedAt(new Date(System.currentTimeMillis() - 1000))
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    private String createValidToken() {
        return createToken(
                "payment-service",
                "wallet-service",
                validClaims(),
                signingKey,
                new Date(System.currentTimeMillis() + 60000)
        );
    }

    @Test
    void validateWalletDebitToken_shouldAcceptValidToken() {
        Claims claims =
                serviceJwtService.validateWalletDebitToken(createValidToken());

        assertEquals(101L, claims.get("userId", Long.class));
        assertEquals("PAY-123",
                claims.get("paymentReference", String.class));
        assertEquals("100.00", claims.get("amount", String.class));
        assertEquals("INR", claims.get("currency", String.class));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongIssuer() {
        String token = createToken(
                "identity-service",
                "wallet-service",
                validClaims(),
                signingKey,
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongAudience() {
        String token = createToken(
                "payment-service",
                "identity-service",
                validClaims(),
                signingKey,
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongTokenType() {
        Map<String, Object> claims = validClaims();
        claims.put("tokenType", "access");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongServiceIdentity() {
        Map<String, Object> claims = validClaims();
        claims.put("serviceName", "identity-service");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongScope() {
        Map<String, Object> claims = validClaims();
        claims.put("scope", "wallet:credit");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectExpiredToken() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                validClaims(),
                signingKey,
                new Date(System.currentTimeMillis() - 1000)
        );

        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingExpiration() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                validClaims(),
                signingKey,
                null
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingIssuedAt() {

        var builder = Jwts.builder()
                .issuer("payment-service")
                .subject("payment-service")
                .audience()
                .add("wallet-service")
                .and();

        validClaims().forEach(builder::claim);

        String token = builder
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingUserId() {
        Map<String, Object> claims = validClaims();
        claims.remove("userId");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectZeroUserId() {
        Map<String, Object> claims = validClaims();
        claims.put("userId", 0L);

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectNegativeUserId() {
        Map<String, Object> claims = validClaims();
        claims.put("userId", -101L);

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMalformedUserId() {
        Map<String, Object> claims = validClaims();
        claims.put("userId", "abc");

        String token = createToken(
                "payment-service",
                "wallet-service",
                claims,
                signingKey,
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingPaymentReference() {
        Map<String, Object> claims = validClaims();
        claims.remove("paymentReference");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectBlankPaymentReference() {
        Map<String, Object> claims = validClaims();
        claims.put("paymentReference", "   ");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingAmount() {
        Map<String, Object> claims = validClaims();
        claims.remove("amount");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMalformedAmount() {
        Map<String, Object> claims = validClaims();
        claims.put("amount", "not-a-number");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectZeroAmount() {
        Map<String, Object> claims = validClaims();
        claims.put("amount", "0.00");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectNegativeAmount() {
        Map<String, Object> claims = validClaims();
        claims.put("amount", "-100.00");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMissingCurrency() {
        Map<String, Object> claims = validClaims();
        claims.remove("currency");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectInvalidCurrencyFormat() {
        Map<String, Object> claims = validClaims();
        claims.put("currency", "inr");

        String token = createToken(
                "payment-service", "wallet-service", claims,
                signingKey, new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongSigningKey() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                new byte[]{
                        1, 1, 1, 1, 1, 1, 1, 1,
                        1, 1, 1, 1, 1, 1, 1, 1,
                        1, 1, 1, 1, 1, 1, 1, 1,
                        1, 1, 1, 1, 1, 1, 1, 1
                }
        );

        String token = createToken(
                "payment-service",
                "wallet-service",
                validClaims(),
                wrongKey,
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token));
    }

    @Test
    void validateWalletDebitToken_shouldRejectMalformedToken() {
        assertThrows(RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken("not-a-jwt"));
    }
}