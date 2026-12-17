package com.payflow.identity.service;

import com.payflow.identity.dto.TokenPair;
import com.payflow.identity.entity.RefreshToken;
import com.payflow.identity.entity.User;
import com.payflow.identity.exception.RefreshTokenExpiredException;
import com.payflow.identity.exception.RefreshTokenNotFoundException;
import com.payflow.identity.repository.RefreshTokenRepository;
import com.payflow.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;\nimport java.util.UUID;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    @Mock
    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                refreshTokenService,
                "refreshTokenExpiration",
                604800000L
        );
    }

    @Test
    void shouldCreateRefreshToken() {

        when(user.getId()).thenReturn(1L);\n        when(user.getPublicId()).thenReturn(PUBLIC_USER_ID);
        when(user.getEmail()).thenReturn("test@example.com");

        when(jwtService.generateRefreshToken(
                1L,
                "test@example.com"
        )).thenReturn("sample-refresh-token");

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken result =
                refreshTokenService.createRefreshToken(user);

        assertNotNull(result);
        assertEquals("sample-refresh-token", result.getToken());
        assertEquals(user, result.getUser());
        assertFalse(result.isRevoked());

        verify(jwtService).generateRefreshToken(
                1L,
                "test@example.com"
        );
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void shouldValidateRefreshToken() {

        String token = "valid-refresh-token";

        RefreshToken refreshToken = new RefreshToken(
                token,
                LocalDateTime.now().plusDays(7),
                user
        );

        when(refreshTokenRepository.findByTokenAndRevokedFalse(token))
                .thenReturn(Optional.of(refreshToken));

        RefreshToken result =
                refreshTokenService.validateRefreshToken(token);

        assertNotNull(result);
        assertEquals(token, result.getToken());
        assertFalse(result.isRevoked());
    }

    @Test
    void shouldRejectExpiredRefreshToken() {

        String token = "expired-refresh-token";

        RefreshToken refreshToken = new RefreshToken(
                token,
                LocalDateTime.now().minusDays(1),
                user
        );

        when(refreshTokenRepository.findByTokenAndRevokedFalse(token))
                .thenReturn(Optional.of(refreshToken));

        assertThrows(
                RefreshTokenExpiredException.class,
                () -> refreshTokenService.validateRefreshToken(token)
        );
    }

    @Test
    void shouldRejectRevokedRefreshToken() {

        String token = "revoked-refresh-token";

        when(refreshTokenRepository.findByTokenAndRevokedFalse(token))
                .thenReturn(Optional.empty());

        assertThrows(
                RefreshTokenNotFoundException.class,
                () -> refreshTokenService.validateRefreshToken(token)
        );
    }

    @Test
    void shouldRevokeRefreshTokenSuccessfully() {

        String token = "refresh-token-to-revoke";

        RefreshToken refreshToken = new RefreshToken(
                token,
                LocalDateTime.now().plusDays(7),
                user
        );

        when(refreshTokenRepository.findByTokenAndRevokedFalse(token))
                .thenReturn(Optional.of(refreshToken));

        refreshTokenService.revokeRefreshToken(token);

        assertTrue(refreshToken.isRevoked());

        verify(refreshTokenRepository).save(refreshToken);
    }

    @Test
    void shouldRotateRefreshTokenSuccessfully() {

        String oldToken = "old-refresh-token";
        String newRefreshTokenValue = "new-refresh-token";
        String newAccessTokenValue = "new-access-token";

        when(user.getId()).thenReturn(1L);
        when(user.getEmail()).thenReturn("test@example.com");

        RefreshToken currentToken = new RefreshToken(
                oldToken,
                LocalDateTime.now().plusDays(7),
                user
        );

        when(refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(oldToken))
                .thenReturn(Optional.of(currentToken));

        when(jwtService.generateRefreshToken(
                1L,
                "test@example.com"
        )).thenReturn(newRefreshTokenValue);

        when(jwtService.geneerateToken(
                1L,
                "test@example.com"
        )).thenReturn(newAccessTokenValue);

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TokenPair result =
                refreshTokenService.rotateRefreshToken(oldToken);

        assertNotNull(result);
        assertEquals(newAccessTokenValue, result.accessToken());
        assertEquals(newRefreshTokenValue, result.refreshToken());

        assertTrue(currentToken.isRevoked());

        verify(refreshTokenRepository)
                .findByTokenAndRevokedFalseForUpdate(oldToken);

        verify(refreshTokenRepository, times(2))
                .save(any(RefreshToken.class));

        verify(jwtService).geneerateToken(
                1L,
                "test@example.com"
        );
    }

    @Test
    void shouldRejectUnknownOrRevokedTokenDuringRotation() {

        String token = "unknown-or-revoked-token";

        when(refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(token))
                .thenReturn(Optional.empty());

        assertThrows(
                RefreshTokenNotFoundException.class,
                () -> refreshTokenService.rotateRefreshToken(token)
        );

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectExpiredTokenDuringRotation() {

        String token = "expired-refresh-token";

        RefreshToken expiredToken = new RefreshToken(
                token,
                LocalDateTime.now().minusDays(1),
                user
        );

        when(refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(token))
                .thenReturn(Optional.of(expiredToken));

        assertThrows(
                RefreshTokenExpiredException.class,
                () -> refreshTokenService.rotateRefreshToken(token)
        );

        assertFalse(expiredToken.isRevoked());

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectReuseOfOldRefreshToken() {

        String oldToken = "already-used-refresh-token";

        when(refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(oldToken))
                .thenReturn(Optional.empty());

        assertThrows(
                RefreshTokenNotFoundException.class,
                () -> refreshTokenService.rotateRefreshToken(oldToken)
        );

        verify(refreshTokenRepository)
                .findByTokenAndRevokedFalseForUpdate(oldToken);

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));
    }

    @Test
    void shouldPropagateAccessTokenGenerationFailure() {

        String oldToken = "old-refresh-token";

        when(user.getId()).thenReturn(1L);
        when(user.getEmail()).thenReturn("test@example.com");

        RefreshToken currentToken = new RefreshToken(
                oldToken,
                LocalDateTime.now().plusDays(7),
                user
        );

        when(refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(oldToken))
                .thenReturn(Optional.of(currentToken));

        when(jwtService.generateRefreshToken(
                1L,
                "test@example.com"
        )).thenReturn("new-refresh-token");

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(jwtService.geneerateToken(
                1L,
                "test@example.com"
        )).thenThrow(new IllegalStateException(
                "Access token generation failed"
        ));

        assertThrows(
                IllegalStateException.class,
                () -> refreshTokenService.rotateRefreshToken(oldToken)
        );

        assertTrue(currentToken.isRevoked());

        verify(refreshTokenRepository, times(2))
                .save(any(RefreshToken.class));
    }
}