package com.payflow.wallet.repository;

import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DataJpaTest
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(WalletService.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class WalletTransactionAtomicityIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("wallet_atomicity_test_db")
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

    @MockitoSpyBean
    private WalletTransactionRepository transactionRepositorySpy;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @BeforeEach
    void setUp() {
        walletTransactionRepository.deleteAll();
        walletRepository.deleteAll();
    }

    @Test
    void creditWallet_ledgerPersistenceFails_rollsBackBalance() {

        Long userId = 501L;

        walletRepository.saveAndFlush(
                new Wallet(
                        userId,
                        new BigDecimal("1000.00"),
                        "INR"
                )
        );

        doThrow(new DataIntegrityViolationException(
                "Simulated ledger persistence failure"
        )).when(transactionRepositorySpy)
                .save(any(WalletTransaction.class));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> walletService.creditWallet(
                        userId,
                        new BigDecimal("200.00")
                )
        );

        Wallet walletAfterFailure = walletRepository
                .findByUserId(userId)
                .orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00")
                        .compareTo(walletAfterFailure.getBalance())
        );

        assertEquals(
                0,
                walletTransactionRepository
                        .findByUserId(userId, PageRequest.of(0, 10))
                        .getTotalElements()
        );
    }

    @Test
    void debitWallet_ledgerPersistenceFails_rollsBackBalance() {

        Long userId = 502L;

        walletRepository.saveAndFlush(
                new Wallet(
                        userId,
                        new BigDecimal("1000.00"),
                        "INR"
                )
        );

        doThrow(new DataIntegrityViolationException(
                "Simulated ledger persistence failure"
        )).when(transactionRepositorySpy)
                .save(any(WalletTransaction.class));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("200.00"),
                        "INR"
                )
        );

        Wallet walletAfterFailure = walletRepository
                .findByUserId(userId)
                .orElseThrow();

        assertEquals(
                0,
                new BigDecimal("1000.00")
                        .compareTo(walletAfterFailure.getBalance())
        );

        assertEquals(
                0,
                walletTransactionRepository
                        .findByUserId(userId, PageRequest.of(0, 10))
                        .getTotalElements()
        );
    }
}
