package com.payflow.wallet.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.math.BigDecimal;

@Service
public class ServiceJwtService {

    @Value("${service-jwt.secret}")
    private String secretKey;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims validateWalletDebitToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .requireIssuer("payment-service")
                .requireAudience("wallet-service")
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (claims.getExpiration() == null) {
            throw new IllegalArgumentException("Service token expiration is required");
        }

        if (claims.getIssuedAt() == null) {
            throw new IllegalArgumentException(
                    "Service token issued-at claim is required"
            );
        }

        if (!"service".equals(claims.get("tokenType", String.class))) {
            throw new IllegalArgumentException("Invalid service token type");
        }

        if (!"payment-service".equals(
                claims.get("serviceName", String.class))) {
            throw new IllegalArgumentException("Invalid service identity");
        }

        if (!"wallet:debit".equals(claims.get("scope", String.class))) {
            throw new IllegalArgumentException("Insufficient service permission");
        }

        Long userId = claims.get("userId", Long.class);
        String paymentReference =
                claims.get("paymentReference", String.class);
        String amount = claims.get("amount", String.class);
        String currency = claims.get("currency", String.class);

        if (userId == null || userId <= 0
                || paymentReference == null || paymentReference.isBlank()
                || amount == null || currency == null
                || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid service token claims");
        }

        try {
            if (new BigDecimal(amount).signum() <= 0) {
                throw new IllegalArgumentException("Invalid payment amount");
            }
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid payment amount");
        }

        return claims;
    }
}