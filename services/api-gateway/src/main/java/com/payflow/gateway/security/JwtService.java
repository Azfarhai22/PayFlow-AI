package com.payflow.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secretKey;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims validateToken(String token) {
        return Jwts.parser()
                .verifyWith( getSigningKey() )
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
    public boolean isAccessToken(String token) {
        Claims claims = validateToken(token);

        String tokenType = claims.get("tokenType", String.class);
        Long userId = claims.get("userId", Long.class);

        return "access".equals(tokenType)
                && userId != null
                && userId > 0;
    }

}
