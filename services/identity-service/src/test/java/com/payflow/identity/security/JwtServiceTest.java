package com.payflow.identity.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final UUID PUBLIC_USER_ID =
            UUID.fromString("7b3c6f12-8f4a-4d7b-9a21-123456789abc");

    private JwtService jwtService;

    @BeforeEach
    void setup() {
        jwtService = new JwtService();

        String testSecret = Base64.getEncoder().encodeToString(
                "01234567890123456789012345678901".getBytes()
        );

        ReflectionTestUtils.setField(jwtService, "secretKey", testSecret);
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", 900000L);
        ReflectionTestUtils.setField(jwtService, "refreshTokenExpiration", 604800000L);
    }

    private String createJwtServiceWithDifferentSecret() {
        JwtService anotherJwtService = new JwtService();

        String anotherSecret = Base64.getEncoder().encodeToString(
                "98765432109876543210987654321098".getBytes()
        );

        ReflectionTestUtils.setField(anotherJwtService, "secretKey", anotherSecret);
        ReflectionTestUtils.setField(anotherJwtService, "accessTokenExpiration", 900000L);
        ReflectionTestUtils.setField(anotherJwtService, "refreshTokenExpiration", 604800000L);

        return anotherJwtService.geneerateToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );
    }

    @Test
    void shouldGenerateAccessTokenWithInternalAndPublicUserIds() {
        String token = jwtService.geneerateToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertEquals("azfar@example.com", jwtService.extractEmail(token));
        assertTrue(jwtService.isAccessToken(token));

        Claims claims = Jwts.parser()
                .verifyWith((javax.crypto.SecretKey) ReflectionTestUtils.invokeMethod(jwtService, "getSigningKey"))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals(1, ((Number) claims.get("userId")).longValue());
        assertEquals(PUBLIC_USER_ID.toString(), claims.get("publicUserId"));
    }

    @Test
    void shouldGenerateRefreshTokenSuccessfully() {
        String token = jwtService.generateRefreshToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertTrue(jwtService.isRefreshToken(token));
        assertEquals("azfar@example.com", jwtService.extractEmail(token));
    }

    @Test
    void shouldReturnFalseWhenAccessTokenIsCheckedAsRefreshToken() {
        String token = jwtService.geneerateToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertFalse(jwtService.isRefreshToken(token));
    }

    @Test
    void shouldIdentifyAccessTokenSuccessfully() {
        String token = jwtService.geneerateToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertTrue(jwtService.isAccessToken(token));
    }

    @Test
    void shouldNotIdentifyRefreshTokenAsAccessToken() {
        String token = jwtService.generateRefreshToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertFalse(jwtService.isAccessToken(token));
    }

    @Test
    void shouldRejectMalformedAccessToken() {
        assertThrows(
                JwtException.class,
                () -> jwtService.isAccessToken("this-is-not-a-valid-jwt")
        );
    }

    @Test
    void shouldRejectExpiredAccessToken() {
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", -1000L);

        String expiredToken = jwtService.geneerateToken(
                1L, PUBLIC_USER_ID, "azfar@example.com"
        );

        assertThrows(
                JwtException.class,
                () -> jwtService.isAccessToken(expiredToken)
        );
    }

    @Test
    void shouldRejectTokenSignedWithDifferentSecret() {
        String token = createJwtServiceWithDifferentSecret();

        assertThrows(
                JwtException.class,
                () -> jwtService.isAccessToken(token)
        );
    }

    @Test
    void shouldRejectInvalidUserIdentity() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.geneerateToken(1L, null, "azfar@example.com")
        );
    }
}
