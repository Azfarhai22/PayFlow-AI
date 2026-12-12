package com.payflow.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private static final String SECRET =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        ReflectionTestUtils.setField(
                jwtService, "secretKey", SECRET
        );

        signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(SECRET)
        );
    }

    private String generateToken(
            String tokenType,
            Date expiration,
            SecretKey key
    ) {
        var builder = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date());

        if (tokenType != null) {
            builder.claim("tokenType", tokenType);
        }

        return builder
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    @Test
    void shouldAcceptValidAccessToken() {
        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() + 60000),
                signingKey
        );

        Claims claims = jwtService.validateToken(token);

        assertEquals("user@example.com", claims.getSubject());
        assertTrue(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectRefreshToken() {
        String token = generateToken(
                "refresh",
                new Date(System.currentTimeMillis() + 60000),
                signingKey
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithMissingTokenType() {
        String token = generateToken(
                null,
                new Date(System.currentTimeMillis() + 60000),
                signingKey
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithUnexpectedTokenType() {
        String token = generateToken(
                "unknown",
                new Date(System.currentTimeMillis() + 60000),
                signingKey
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectInvalidSignature() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(
                        "YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
                )
        );

        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() + 60000),
                wrongKey
        );

        assertThrows(
                io.jsonwebtoken.security.SignatureException.class,
                () -> jwtService.validateToken(token)
        );
    }

    @Test
    void shouldRejectExpiredToken() {
        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() - 60000),
                signingKey
        );

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.validateToken(token)
        );
    }
}