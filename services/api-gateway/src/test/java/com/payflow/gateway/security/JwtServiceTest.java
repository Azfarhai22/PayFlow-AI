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
            SecretKey key,
            Long userId
    ) {
        var builder = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date());

        if (tokenType != null) {
            builder.claim("tokenType", tokenType);
        }

        if (userId != null) {
            builder.claim("userId", userId);
            builder.claim("publicUserId", "d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101");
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
                signingKey,
                123L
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
                signingKey,
                123L
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithMissingTokenType() {
        String token = generateToken(
                null,
                new Date(System.currentTimeMillis() + 60000),
                signingKey,
                123L
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithUnexpectedTokenType() {
        String token = generateToken(
                "unknown",
                new Date(System.currentTimeMillis() + 60000),
                signingKey,
                123L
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
                wrongKey,
                123L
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
                signingKey,
                123L
        );

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.validateToken(token)
        );
    }

    @Test
    void shouldRejectTokenWithMissingUserId() {
        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() + 60000),
                signingKey,
                null
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithZeroUserId() {
        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() + 60000),
                signingKey,
                0L
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithNegativeUserId() {
        String token = generateToken(
                "access",
                new Date(System.currentTimeMillis() + 60000),
                signingKey,
                -1L
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithNonNumericUserId() {
        String token = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .claim("tokenType", "access")
                .claim("userId", "abc")
                .claim("publicUserId", "d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101")
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithUserIdExceedingLongRange() {
        String token = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .claim("tokenType", "access")
                .claim("userId", "9223372036854775808")
                .claim("publicUserId", "d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101")
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithMissingPublicUserId() {
        String token = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .claim("tokenType", "access")
                .claim("userId", 123L)
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithInvalidPublicUserId() {
        String token = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .claim("tokenType", "access")
                .claim("userId", 123L)
                .claim("publicUserId", "not-a-uuid")
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }
}
