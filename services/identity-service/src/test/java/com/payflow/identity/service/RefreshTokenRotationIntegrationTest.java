package com.payflow.identity.service;

import com.payflow.identity.dto.TokenPair;
import com.payflow.identity.entity.RefreshToken;
import com.payflow.identity.entity.User;
import com.payflow.identity.exception.RefreshTokenNotFoundException;
import com.payflow.identity.repository.RefreshTokenRepository;
import com.payflow.identity.repository.UserRepository;
import com.payflow.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@Testcontainers
class RefreshTokenRotationIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("identity_test_db")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name",
                postgres::getDriverClassName);

        registry.add("spring.jpa.hibernate.ddl-auto",
                () -> "create-drop");

        registry.add("spring.jpa.show-sql", () -> "false");

        registry.add("jwt.refresh-token-expiration", () -> "604800000");
        registry.add("jwt.access-token-expiration", () -> "900000");
        registry.add("jwt.secret",
                () -> "VGhpc0lzQVNlY3JldEtleUZvclRlc3RpbmdPbmx5MTIzNDU2Nzg5MA==");
    }

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private JwtService jwtService;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        reset(jwtService);
    }

    @Test
    void shouldRotateRefreshTokenAndPersistChanges() {

        User user = createUser();

        saveRefreshToken("old-refresh-token", user);

        when(jwtService.generateRefreshToken(user.getId(), user.getPublicId(), user.getEmail()))
                .thenReturn("new-refresh-token");

        when(jwtService.geneerateToken(user.getId(), user.getPublicId(), user.getEmail()))
                .thenReturn("new-access-token");

        TokenPair result =
                refreshTokenService.rotateRefreshToken("old-refresh-token");

        assertEquals("new-access-token", result.accessToken());
        assertEquals("new-refresh-token", result.refreshToken());

        RefreshToken oldToken = refreshTokenRepository
                .findByToken("old-refresh-token")
                .orElseThrow();

        RefreshToken newToken = refreshTokenRepository
                .findByToken("new-refresh-token")
                .orElseThrow();

        assertTrue(oldToken.isRevoked());
        assertFalse(newToken.isRevoked());
        assertEquals(user.getId(), newToken.getUser().getId());
    }

    @Test
    void shouldRollbackDatabaseChangesWhenAccessTokenGenerationFails() {

        User user = createUser();

        saveRefreshToken("rollback-refresh-token", user);

        when(jwtService.generateRefreshToken(user.getId(), user.getPublicId(), user.getEmail()))
                .thenReturn("replacement-refresh-token");

        when(jwtService.geneerateToken(user.getId(), user.getPublicId(), user.getEmail()))
                .thenThrow(new IllegalStateException(
                        "Access token generation failed"
                ));

        assertThrows(
                IllegalStateException.class,
                () -> refreshTokenService.rotateRefreshToken(
                        "rollback-refresh-token"
                )
        );

        RefreshToken oldToken = refreshTokenRepository
                .findByToken("rollback-refresh-token")
                .orElseThrow();

        assertFalse(oldToken.isRevoked());

        assertTrue(refreshTokenRepository
                .findByToken("replacement-refresh-token")
                .isEmpty());
    }

    @Test
    void shouldAllowOnlyOneConcurrentRefreshRequest() throws Exception {

        User user = createUser();

        saveRefreshToken("concurrent-refresh-token", user);

        CountDownLatch firstRequestInsideTransaction =
                new CountDownLatch(1);

        CountDownLatch releaseFirstRequest =
                new CountDownLatch(1);

        when(jwtService.generateRefreshToken(user.getId(), user.getPublicId(), user.getEmail()))
                .thenReturn("concurrent-new-refresh-token");

        try {
            doAnswer(invocation -> {
                firstRequestInsideTransaction.countDown();

                if (!releaseFirstRequest.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Timed out waiting to release first request"
                    );
                }

                return "concurrent-new-access-token";

            }).when(jwtService).geneerateToken(
                    user.getId(),
                    user.getPublicId(),
                    user.getEmail()
            );

            ExecutorService executor = Executors.newFixedThreadPool(2);

            try {
                Future<TokenPair> firstRequest = executor.submit(
                        () -> refreshTokenService.rotateRefreshToken(
                                "concurrent-refresh-token"
                        )
                );

                assertTrue(firstRequestInsideTransaction.await(
                        10, TimeUnit.SECONDS
                ));

                Future<TokenPair> secondRequest = executor.submit(
                        () -> refreshTokenService.rotateRefreshToken(
                                "concurrent-refresh-token"
                        )
                );

                releaseFirstRequest.countDown();

                TokenPair firstResult = firstRequest.get(
                        10, TimeUnit.SECONDS
                );

                assertEquals(
                        "concurrent-new-refresh-token",
                        firstResult.refreshToken()
                );

                ExecutionException exception = assertThrows(
                        ExecutionException.class,
                        () -> secondRequest.get(10, TimeUnit.SECONDS)
                );

                assertInstanceOf(
                        RefreshTokenNotFoundException.class,
                        exception.getCause()
                );

                RefreshToken oldToken = refreshTokenRepository
                        .findByToken("concurrent-refresh-token")
                        .orElseThrow();

                assertTrue(oldToken.isRevoked());

                assertTrue(refreshTokenRepository
                        .findByToken("concurrent-new-refresh-token")
                        .isPresent());

            } finally {
                releaseFirstRequest.countDown();
                executor.shutdownNow();
            }

        } finally {
            releaseFirstRequest.countDown();
        }
    }

    private User createUser() {
        User user = new User(
                "Integration Test User",
                "integration-test@example.com",
                "encoded-test-password"
        );

        User persistedUser = userRepository.saveAndFlush(user);
        assertNotNull(persistedUser.getPublicId(),
                "A public UUID must be assigned when a user is persisted");
        return persistedUser;
    }

    private void saveRefreshToken(String token, User user) {
        RefreshToken refreshToken = new RefreshToken(
                token,
                LocalDateTime.now().plusDays(7),
                user
        );

        refreshTokenRepository.saveAndFlush(refreshToken);
    }
}
