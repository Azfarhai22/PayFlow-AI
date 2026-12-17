package com.payflow.wallet.security;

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

    private static final String SECRET =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String PUBLIC_USER_ID =
            "d9a8b75e-4b16-4f5c-a2d7-3b92b7b9e101";

    private JwtService jwtService;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", SECRET);
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET));
    }

    private String createToken(String tokenType, Object userId, String publicUserId) {
        var builder = Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000));

        if (tokenType != null) {
            builder.claim("tokenType", tokenType);
        }
        if (userId != null) {
            builder.claim("userId", userId);
        }
        if (publicUserId != null) {
            builder.claim("publicUserId", publicUserId);
        }

        return builder.signWith(signingKey).compact();
    }

    @Test
    void shouldAcceptAccessTokenWithValidInternalAndPublicUserIds() {
        String token = createToken("access", 101L, PUBLIC_USER_ID);

        assertTrue(jwtService.isAccessToken(token));
        assertEquals(101L, jwtService.extractUserId(token));
    }

    @Test
    void shouldRejectTokenWithMissingPublicUserId() {
        String token = createToken("access", 101L, null);

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithInvalidPublicUserId() {
        String token = createToken("access", 101L, "not-a-uuid");

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithMissingInternalUserId() {
        String token = createToken("access", null, PUBLIC_USER_ID);

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithZeroInternalUserId() {
        String token = createToken("access", 0L, PUBLIC_USER_ID);

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectRefreshTokenEvenWhenBothUserIdsAreValid() {
        String token = createToken("refresh", 101L, PUBLIC_USER_ID);

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectTokenWithMissingTokenType() {
        String token = createToken(null, 101L, PUBLIC_USER_ID);

        assertFalse(jwtService.isAccessToken(token));
    }
}
