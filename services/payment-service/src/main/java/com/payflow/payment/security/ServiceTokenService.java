package com.payflow.payment.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Service
public class ServiceTokenService {

    @Value("${service-jwt.secret}")
    private String secretKey;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateWalletDebitToken(
            Long userId,
            String paymentReference,
            BigDecimal amount,
            String currency
    ) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Invalid payment amount");
        }

        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency");
        }

        Instant now = Instant.now();

        return Jwts.builder()
                .issuer("payment-service")
                .subject("payment-service")
                .audience()
                .add("wallet-service")
                .and()
                .claim("tokenType", "service")
                .claim("serviceName", "payment-service")
                .claim("scope", "wallet:debit")
                .claim("userId", userId)
                .claim("paymentReference", paymentReference)
                .claim("amount", amount.toPlainString())
                .claim("currency", currency)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(60, ChronoUnit.SECONDS)))
                .signWith(getSigningKey())
                .compact();
    }
}