package com.payflow.wallet.idempotency;

import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.repository.WalletRepository;
import com.payflow.wallet.repository.WalletTransactionRepository;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({
        WalletService.class,
        IdempotencyService.class,
        JacksonAutoConfiguration.class
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class IdempotencyServiceIntegrationTest {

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
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Autowired
    private IdempotencyService idempotencyService;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @BeforeEach
    @Transactional
    void cleanDatabase() {
        walletTransactionRepository.deleteAll();
        idempotencyRecordRepository.deleteAll();
        walletRepository.deleteAll();
    }

    @Test
    void sameKeyAndSameRequest_executesOperationOnlyOnce() {

        Long userId = 101L;
        String idempotencyKey = "credit-test-001";

        String requestHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                new BigDecimal("500.00"),
                "INR"
        );

        AtomicInteger executionCount = new AtomicInteger(0);

        String firstResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> {
                    executionCount.incrementAndGet();
                    return "CREDIT_SUCCESS";
                },
                String.class
        );

        String secondResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> {
                    executionCount.incrementAndGet();
                    return "CREDIT_SUCCESS";
                },
                String.class
        );

        assertEquals("CREDIT_SUCCESS", firstResponse);
        assertEquals("CREDIT_SUCCESS", secondResponse);
        assertEquals(1, executionCount.get());
    }

    @Test
    void sameKeyWithDifferentRequest_returnsConflict() {

        Long userId = 102L;
        String idempotencyKey = "credit-test-002";

        String firstHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                new BigDecimal("500.00"),
                "INR"
        );

        idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                firstHash,
                () -> "CREDIT_SUCCESS",
                String.class
        );

        String differentHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                new BigDecimal("1000.00"),
                "INR"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> idempotencyService.executeIdempotently(
                        userId,
                        idempotencyKey,
                        differentHash,
                        () -> "CREDIT_SUCCESS",
                        String.class
                )
        );

        assertEquals(
                org.springframework.http.HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    @Test
    void debitRetryWithSameKey_executesOnlyOnce() {

        Long userId = 103L;
        String idempotencyKey = "debit-test-001";

        String requestHash = idempotencyService.generateRequestHash(
                "DEBIT",
                userId,
                new BigDecimal("200.00"),
                "INR"
        );

        AtomicInteger executionCount = new AtomicInteger(0);

        String firstResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> {
                    executionCount.incrementAndGet();
                    return "DEBIT_SUCCESS";
                },
                String.class
        );

        String retryResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> {
                    executionCount.incrementAndGet();
                    return "DEBIT_SUCCESS";
                },
                String.class
        );

        assertEquals("DEBIT_SUCCESS", firstResponse);
        assertEquals("DEBIT_SUCCESS", retryResponse);
        assertEquals(1, executionCount.get());
    }

    @Test
    void duplicateCreditRequest_updatesWalletBalanceOnlyOnce() {

        Long userId = 201L;
        String idempotencyKey = "real-credit-test-001";
        BigDecimal amount = new BigDecimal("500.00");

        walletRepository.saveAndFlush(
                new Wallet(userId, new BigDecimal("1000.00"), "INR")
        );

        String requestHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                amount,
                "INR"
        );

        String firstResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> walletService.creditWallet(userId, amount)
                        .getBalance().toPlainString(),
                String.class
        );

        String retryResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> walletService.creditWallet(userId, amount)
                        .getBalance().toPlainString(),
                String.class
        );

        Wallet updatedWallet = walletRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals("1500.00", firstResponse);
        assertEquals(firstResponse, retryResponse);
        assertEquals(
                0,
                new BigDecimal("1500.00").compareTo(updatedWallet.getBalance())
        );
    }

    @Test
    void duplicateDebitRequest_updatesWalletBalanceOnlyOnce() {

        Long userId = 202L;
        String idempotencyKey = "real-debit-test-001";
        BigDecimal amount = new BigDecimal("200.00");

        walletRepository.saveAndFlush(
                new Wallet(userId, new BigDecimal("1000.00"), "INR")
        );

        String requestHash = idempotencyService.generateRequestHash(
                "DEBIT",
                userId,
                amount,
                "INR"
        );

        String firstResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> walletService.debitWallet(userId, amount)
                        .getBalance().toPlainString(),
                String.class
        );

        String retryResponse = idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> walletService.debitWallet(userId, amount)
                        .getBalance().toPlainString(),
                String.class
        );

        Wallet updatedWallet = walletRepository.findByUserId(userId)
                .orElseThrow();

        var transactions = walletTransactionRepository.findByUserId(
                userId,
                PageRequest.of(0, 10)
        );

        assertEquals(1, transactions.getTotalElements());

        assertEquals("800.00", firstResponse);
        assertEquals(firstResponse, retryResponse);
        assertEquals(
                0,
                new BigDecimal("800.00").compareTo(updatedWallet.getBalance())
        );
    }

    @Test
    void concurrentDuplicateRequests_executeCreditOnlyOnce() throws Exception {

        Long userId = 303L;
        String idempotencyKey = "concurrent-credit-test-001";
        BigDecimal amount = new BigDecimal("500.00");

        walletRepository.saveAndFlush(
                new Wallet(userId, new BigDecimal("1000.00"), "INR")
        );

        String requestHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                amount,
                "INR"
        );

        int requestCount = 10;
        AtomicInteger executionCount = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        CountDownLatch ready = new CountDownLatch(requestCount);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < requestCount; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    return idempotencyService.executeIdempotently(
                            userId,
                            idempotencyKey,
                            requestHash,
                            () -> {
                                executionCount.incrementAndGet();
                                return walletService.creditWallet(userId, amount)
                                        .getBalance().toPlainString();
                            },
                            String.class
                    );
                }));
            }

            assertEquals(true, ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            for (Future<String> future : futures) {
                assertEquals("1500.00", future.get(30, TimeUnit.SECONDS));
            }

        } finally {
            executor.shutdownNow();
        }

        Wallet updatedWallet = walletRepository.findByUserId(userId)
                .orElseThrow();

        var transactions = walletTransactionRepository.findByUserId(
                userId,
                PageRequest.of(0, 20)
        );

        assertEquals(1, executionCount.get());
        assertEquals(
                0,
                new BigDecimal("1500.00")
                        .compareTo(updatedWallet.getBalance())
        );
        assertEquals(1, transactions.getTotalElements());
    }


    @Test
    void differentCurrency_generatesDifferentRequestHash() {

        Long userId = 401L;
        BigDecimal amount = new BigDecimal("100.00");

        String inrHash = idempotencyService.generateRequestHash(
                "DEBIT", userId, amount, "INR"
        );

        String usdHash = idempotencyService.generateRequestHash(
                "DEBIT", userId, amount, "USD"
        );

        org.junit.jupiter.api.Assertions.assertNotEquals(inrHash, usdHash);
    }

    @Test
    void debitWithCurrencyMismatch_rejectsRequestAndPreservesBalance() {

        Long userId = 402L;
        BigDecimal amount = new BigDecimal("200.00");

        walletRepository.saveAndFlush(
                new Wallet(userId, new BigDecimal("1000.00"), "INR")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(userId, amount, "USD")
        );

        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(wallet.getBalance())
        );
    }

}
