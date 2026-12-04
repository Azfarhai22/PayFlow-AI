
package com.payflow.wallet.repository;

import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(WalletService.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class WalletRepositoryIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("wallet_test_db")
                    .withUsername("test_user")
                    .withPassword("test_password")
                    .withEnv("TZ", "UTC")
                    .withCommand("postgres", "-c", "timezone=UTC");

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {

        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Test
    void saveWalletAndFindByUserId_success() {

        // Arrange
        Wallet wallet = new Wallet(
                101L,
                new BigDecimal("1250.50"),
                "INR"
        );

        Wallet savedWallet = walletRepository.saveAndFlush(wallet);

        Wallet retrievedWallet = walletRepository
                .findByUserId(101L)
                .orElseThrow();

        assertNotNull(savedWallet.getId());
        assertEquals(101L, retrievedWallet.getUserId());

        assertEquals(
                0,
                new BigDecimal("1250.50")
                        .compareTo(retrievedWallet.getBalance())
        );

        assertEquals("INR", retrievedWallet.getCurrency());
        assertNotNull(retrievedWallet.getCreatedAt());
        assertNotNull(retrievedWallet.getUpdatedAt());
    }

    @Test
    void findByUserId_walletNotFound_returnsEmpty() {

        var result = walletRepository.findByUserId(999L);

        assertTrue(result.isEmpty());
    }

    @Test
    void saveWallet_duplicateUserId_throwsException() {

        Wallet firstWallet = new Wallet(
                303L,
                new BigDecimal("1000.00"),
                "INR"
        );

        Wallet duplicateWallet = new Wallet(
                303L,
                new BigDecimal("2000.00"),
                "INR"
        );

        walletRepository.saveAndFlush(firstWallet);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> walletRepository.saveAndFlush(duplicateWallet)
        );
    }

    @Test
    void concurrentCredits_shouldNotLoseUpdates() throws Exception {

        int numberOfRequests = 10;
        Long userId = 202L;

        walletRepository.saveAndFlush(
                new Wallet(userId, new BigDecimal("1000.00"), "INR")
        );

        ExecutorService executor = Executors.newFixedThreadPool(numberOfRequests);
        CountDownLatch ready = new CountDownLatch(numberOfRequests);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < numberOfRequests; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Start timeout");
                    }

                    walletService.creditWallet(
                            userId,
                            new BigDecimal("100.00")
                    );

                    return null;
                }));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }

        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }

        Wallet updatedWallet = walletRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals(
                0,
                new BigDecimal("2000.00").compareTo(updatedWallet.getBalance())
        );

        Page<WalletTransaction> transactions =
                walletTransactionRepository.findByUserId(userId, PageRequest.of(0, 20));

        assertEquals(10, transactions.getTotalElements());
    }
}
