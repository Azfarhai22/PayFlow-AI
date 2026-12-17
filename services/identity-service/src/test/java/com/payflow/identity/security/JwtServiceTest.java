package com.payflow.identity.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;\nimport java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

    class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    public void setup() {
        jwtService = new JwtService();

        String testSecret = java.util.Base64.getEncoder()
                .encodeToString(
                        "01234567890123456789012345678901".getBytes()
                );

        ReflectionTestUtils.setField(jwtService, "secretKey", testSecret);
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", 900000L);
        ReflectionTestUtils.setField(jwtService, "refreshTokenExpiration", 604800000L);
    }

        private String createJwtServiceWithDifferentSecret() {
            JwtService anotherJwtService = new JwtService();

            String anotherSecret = Base64.getEncoder()
                    .encodeToString(
                            "98765432109876543210987654321098".getBytes()
                    );

            ReflectionTestUtils.setField(
                    anotherJwtService,
                    "secretKey",
                    anotherSecret
            );

            ReflectionTestUtils.setField(
                    anotherJwtService,
                    "accessTokenExpiration",
                    900000L
            );

            ReflectionTestUtils.setField(
                    anotherJwtService,
                    "refreshTokenExpiration",
                    604800000L
            );

            return anotherJwtService.geneerateToken(
                    1L,
                    "azfar@example.com"
            );
        }

    @Test
    void shouldGenerateAccessTokenSuccessfully() {

        String token = jwtService.geneerateToken(
                1L,
                "azfar@example.com"
        );
        assertNotNull(token);
        assertFalse(token.isBlank());

        String email = jwtService.extractEmail(token);

        assertEquals("azfar@example.com", email);
    }
    @Test
    void shouldGenerateRefreshTokenSuccessfully() {
        String token = jwtService.generateRefreshToken(
                1L,
                "azfar@example.com"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());

        assertTrue(jwtService.isRefreshToken(token));

        String email = jwtService.extractEmail(token);

        assertEquals("azfar@example.com", email);
    }
    @Test
    void shouldReturnFalseWhenAccessTokenIsCheckedAsRefreshToken() {
        String token = jwtService.geneerateToken(
                1L,
                "azfar@example.com"
        );
        assertFalse(jwtService.isRefreshToken(token));
    }

        @Test
        void shouldIdentifyAccessTokenSuccessfully() {
            String token = jwtService.geneerateToken(
                    1L,
                    "azfar@example.com"
            );

            assertTrue(jwtService.isAccessToken(token));
        }

        @Test
        void shouldNotIdentifyRefreshTokenAsAccessToken() {
            String token = jwtService.generateRefreshToken(
                    1L,
                    "azfar@example.com"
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

            ReflectionTestUtils.setField(
                    jwtService,
                    "accessTokenExpiration",
                    -1000L
            );

            String expiredToken = jwtService.geneerateToken(
                    1L,
                    "azfar@example.com"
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
}
