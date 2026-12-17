package com.payflow.payment.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String PUBLIC_USER_ID =
            "d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101";

    private JwtService jwtService;
    private SecretKey signingKey;
    private String secret;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        byte[] keyBytes = new byte[32];
        for (int i = 0; i < keyBytes.length; i++) {
            keyBytes[i] = (byte) (i + 1);
        }

        signingKey = Keys.hmacShaKeyFor(keyBytes);
        secret = Base64.getEncoder().encodeToString(keyBytes);

        ReflectionTestUtils.setField(jwtService, "secretKey", secret);
    }

    private String generateToken(String tokenType) {
        return Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("publicUserId", PUBLIC_USER_ID)
                .claim("tokenType", tokenType)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    void shouldAcceptValidAccessToken() {
        String token = generateToken("access");

        assertTrue(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectRefreshToken() {
        String token = generateToken("refresh");

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithoutTokenType() {
        String token = Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("publicUserId", PUBLIC_USER_ID)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldExtractUserIdFromToken() {
        String token = generateToken("access");

        assertEquals(1L, jwtService.extractUserId(token));
    }

    @Test
    void shouldRejectExpiredAccessToken() {
        String token = Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("publicUserId", PUBLIC_USER_ID)
                .claim("tokenType", "access")
                .issuedAt(new Date(System.currentTimeMillis() - 120000))
                .expiration(new Date(System.currentTimeMillis() - 60000))
                .signWith(signingKey)
                .compact();

        assertThrows(
                Exception.class,
                () -> jwtService.isAccessToken(token)
        );
    }

    @Test
    void shouldRejectMalformedToken() {
        assertThrows(
                Exception.class,
                () -> jwtService.isAccessToken("not-a-valid-jwt")
        );
    }

    @Test
    void shouldRejectTokenWithoutUserId() {
        String token = Jwts.builder()
                .subject("1")
                .claim("publicUserId", PUBLIC_USER_ID)
                .claim("tokenType", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectMalformedUserId() {
        String token = Jwts.builder()
                .subject("1")
                .claim("userId", "abc")
                .claim("publicUserId", PUBLIC_USER_ID)
                .claim("tokenType", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithInvalidSignature() {
        String token = generateToken("access");

        byte[] differentKeyBytes = new byte[32];
        SecretKey differentKey = Keys.hmacShaKeyFor(differentKeyBytes);

        String invalidToken = Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("publicUserId", PUBLIC_USER_ID)
                .claim("tokenType", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(differentKey)
                .compact();

        assertThrows(
                Exception.class,
                () -> jwtService.isAccessToken(invalidToken)
        );
    }

    @Test
    void shouldRejectTokenMissingPublicUserId() {
        String token = Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("tokenType", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithInvalidPublicUserId() {
        String token = Jwts.builder()
                .subject("1")
                .claim("userId", 1L)
                .claim("publicUserId", "not-a-uuid")
                .claim("tokenType", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtService.isAccessToken(token));
    }
}
