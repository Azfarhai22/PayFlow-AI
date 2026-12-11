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

    private String createToken(
            String issuer,
            String audience,
            String tokenType,
            String serviceName,
            String scope,
            Date expiration
    ) {
        return Jwts.builder()
                .issuer(issuer)
                .subject("payment-service")
                .audience()
                .add(audience)
                .and()
                .claim("tokenType", tokenType)
                .claim("serviceName", serviceName)
                .claim("scope", scope)
                .claim("userId", 101L)
                .claim("paymentReference", "PAY-123")
                .claim("amount", "100.00")
                .claim("currency", "INR")
                .issuedAt(new Date(System.currentTimeMillis() - 1000))
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    @Test
    void validateWalletDebitToken_shouldAcceptValidToken() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                "service",
                "payment-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() + 60000)
        );

        Claims claims =
                serviceJwtService.validateWalletDebitToken(token);

        assertEquals("PAY-123", claims.get("paymentReference", String.class));
        assertEquals("INR", claims.get("currency", String.class));
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongIssuer() {
        String token = createToken(
                "identity-service",
                "wallet-service",
                "service",
                "payment-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(
                RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongAudience() {
        String token = createToken(
                "payment-service",
                "identity-service",
                "service",
                "payment-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(
                RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongTokenType() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                "access",
                "payment-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongServiceIdentity() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                "service",
                "identity-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }

    @Test
    void validateWalletDebitToken_shouldRejectWrongScope() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                "service",
                "payment-service",
                "wallet:credit",
                new Date(System.currentTimeMillis() + 60000)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }

    @Test
    void validateWalletDebitToken_shouldRejectExpiredToken() {
        String token = createToken(
                "payment-service",
                "wallet-service",
                "service",
                "payment-service",
                "wallet:debit",
                new Date(System.currentTimeMillis() - 1000)
        );

        assertThrows(
                RuntimeException.class,
                () -> serviceJwtService.validateWalletDebitToken(token)
        );
    }
}