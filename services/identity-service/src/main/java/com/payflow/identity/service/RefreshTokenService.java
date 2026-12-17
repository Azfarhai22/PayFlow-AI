package com.payflow.identity.service;

import com.payflow.identity.dto.TokenPair;
import com.payflow.identity.entity.RefreshToken;
import com.payflow.identity.entity.User;
import com.payflow.identity.exception.RefreshTokenExpiredException;
import com.payflow.identity.exception.RefreshTokenNotFoundException;
import com.payflow.identity.repository.RefreshTokenRepository;
import com.payflow.identity.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
    }

    @Transactional
    public RefreshToken createRefreshToken(User user) {

        String token = jwtService.generateRefreshToken(
                user.getId(),
                user.getPublicId(),
                user.getEmail()
        );

        RefreshToken refreshToken = new RefreshToken(
                token,
                LocalDateTime.now().plus(
                        Duration.ofMillis(refreshTokenExpiration)
                ),
                user
        );

        return refreshTokenRepository.save(refreshToken);
    }

    @Transactional
    public TokenPair rotateRefreshToken(String token) {

        RefreshToken currentToken = refreshTokenRepository
                .findByTokenAndRevokedFalseForUpdate(token)
                .orElseThrow(() ->
                        new RefreshTokenNotFoundException(
                                "Refresh token not found or revoked"
                        )
                );

        if (!currentToken.getExpiryDate().isAfter(LocalDateTime.now())) {
            throw new RefreshTokenExpiredException(
                    "Refresh token expired"
            );
        }

        User user = currentToken.getUser();

        // Revoke the existing refresh token.
        currentToken.setRevoked(true);
        refreshTokenRepository.save(currentToken);

        // Generate the replacement refresh token with the same user identity.
        RefreshToken newRefreshToken = createRefreshToken(user);

        // Generate access token before the transaction commits.
        String newAccessToken = jwtService.geneerateToken(
                user.getId(),
                user.getPublicId(),
                user.getEmail()
        );

        return new TokenPair(
                newAccessToken,
                newRefreshToken.getToken()
        );
    }

    @Transactional(readOnly = true)
    public RefreshToken validateRefreshToken(String token) {

        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenAndRevokedFalse(token)
                .orElseThrow(() ->
                        new RefreshTokenNotFoundException(
                                "Refresh token not found or revoked"
                        )
                );

        if (!refreshToken.getExpiryDate().isAfter(LocalDateTime.now())) {
            throw new RefreshTokenExpiredException(
                    "Refresh token expired"
            );
        }

        return refreshToken;
    }

    @Transactional
    public void revokeRefreshToken(String token) {

        RefreshToken refreshToken = refreshTokenRepository
                .findByTokenAndRevokedFalse(token)
                .orElseThrow(() ->
                        new RefreshTokenNotFoundException(
                                "Refresh token not found or already revoked"
                        )
                );

        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);
    }
}