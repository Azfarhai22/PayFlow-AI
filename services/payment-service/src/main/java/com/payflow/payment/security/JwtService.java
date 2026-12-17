package com.payflow.payment.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.UUID;

@Service
public class JwtService {
    @Value("\${jwt.secret}")
    private String secretKey;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims validateToken(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build()
                .parseSignedClaims(token).getPayload();
    }

    public boolean isAccessToken(String token) {
        Claims claims = validateToken(token);
        String tokenType = claims.get("tokenType", String.class);
        Object userIdClaim = claims.get("userId");
        String publicUserIdClaim = claims.get("publicUserId", String.class);
        if (!(userIdClaim instanceof Number) || publicUserIdClaim == null) return false;
        try {
            long userId = Long.parseLong(userIdClaim.toString());
            UUID.fromString(publicUserIdClaim);
            return "access".equals(tokenType) && userId > 0;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public Long extractUserId(String token) {
        return validateToken(token).get("userId", Long.class);
    }

    public UUID extractPublicUserId(String token) {
        return UUID.fromString(validateToken(token).get("publicUserId", String.class));
    }
}
