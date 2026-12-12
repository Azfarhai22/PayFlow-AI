package com.payflow.wallet.service;

import com.payflow.wallet.entity.TransactionType;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.exception.InsufficientBalanceException;
import com.payflow.wallet.repository.WalletRepository;
import com.payflow.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
 class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletTransactionRepository walletTransactionRepository;


    @InjectMocks
    private WalletService walletService;

    @Test
    void createWallet_success() {
        Long userId = 101L;

        Wallet savedWallet = new Wallet(
                userId,
                BigDecimal.ZERO,
                "INR"
        );

        when(walletRepository.existsByUserId(userId))
                .thenReturn(false);

        when(walletRepository.save(any(Wallet.class)))
                .thenReturn(savedWallet);

        Wallet result = walletService.createWallet(userId);

        assertNotNull(result);
        assertEquals(userId, result.getUserId());
        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertEquals("INR", result.getCurrency());

        verify(walletRepository).save(any(Wallet.class));

    }

    @Test
    void createWallet_duplicateUser_throwsException() {

        Long userId = 101L;

        when(walletRepository.existsByUserId(userId))
                .thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.createWallet(userId)
        );

        assertEquals(
                "Wallet already exists for user: 101",
                exception.getMessage()
        );

        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void createWallet_invalidUserId_throwsException() {

        Long userId = -1L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.createWallet(userId)
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletRepository, never()).existsByUserId(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }
    @Test
    void getWalletByUserId_success() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("1000.00"),
                "INR"
        );

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.of(wallet));

        Wallet result = walletService.getWalletByUserId(userId);

        assertNotNull(result);
        assertEquals(userId, result.getUserId());
        assertEquals(new BigDecimal("1000.00"), result.getBalance());
        assertEquals("INR", result.getCurrency());

        verify(walletRepository).findByUserId(userId);
    }

    @Test
    void getWalletByUserId_notFound_throwsException() {

        Long userId = 999L;

        when(walletRepository.findByUserId(userId))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.getWalletByUserId(userId)
        );

        assertEquals(
                "Wallet not found for user: 999",
                exception.getMessage()
        );

        verify(walletRepository).findByUserId(userId);
    }

    @Test
    void creditWallet_success() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("1000.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.creditWallet(
                userId,
                new BigDecimal("500.00")
        );

        assertEquals(
                new BigDecimal("1500.00"),
                result.getBalance()
        );

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository).save(wallet);
        verify(walletTransactionRepository).save(
                argThat(transaction ->
                        transaction.getUserId().equals(userId)
                                && transaction.getType() == TransactionType.CREDIT
                                && transaction.getAmount().compareTo(new BigDecimal("500.00")) == 0
                                && transaction.getBalanceAfter().compareTo(new BigDecimal("1500.00")) == 0
                                && transaction.getStatus().equals("SUCCESS")
                )
        );
    }

    @Test
    void creditWallet_invalidAmount_throwsException() {

        Long userId = 101L;
        BigDecimal amount = BigDecimal.ZERO;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.creditWallet(userId, amount)
        );

        assertEquals(
                "Credit amount must be greater than zero",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void creditWallet_invalidDecimalPlaces_throwsException() {

        Long userId = 101L;
        BigDecimal amount = new BigDecimal("100.123");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.creditWallet(userId, amount)
        );

        assertEquals(
                "Credit amount can have maximum 2 decimal places",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void creditWallet_walletNotFound_throwsException() {

        Long userId = 999L;

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.creditWallet(
                        userId,
                        new BigDecimal("500.00")
                )
        );

        assertEquals(
                "Wallet not found for user: 999",
                exception.getMessage()
        );

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void creditWallet_invalidUserId_throwsException() {

        Long userId = -1L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.creditWallet(
                        userId,
                        new BigDecimal("500.00")
                )
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void creditWallet_nullAmount_throwsException() {

        Long userId = 101L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.creditWallet(userId, null)
        );

        assertEquals(
                "Credit amount must be greater than zero",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void createWallet_nullUserId_throwsException() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.createWallet(null)
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletRepository, never()).existsByUserId(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }


    @Test
    void debitWallet_success() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("1000.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.debitWallet(
                userId,
                new BigDecimal("300.00")
        );

        assertEquals(
                new BigDecimal("700.00"),
                result.getBalance()
        );

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository).save(wallet);
        verify(walletTransactionRepository).save(
                argThat(transaction ->
                        transaction.getUserId().equals(userId)
                                && transaction.getType() == TransactionType.DEBIT
                                && transaction.getAmount().compareTo(new BigDecimal("300.00")) == 0
                                && transaction.getBalanceAfter().compareTo(new BigDecimal("700.00")) == 0
                                && transaction.getStatus().equals("SUCCESS")
                )
        );
    }

    @Test
    void debitWallet_insufficientBalance_throwsException() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("100.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        InsufficientBalanceException exception = assertThrows(
                InsufficientBalanceException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("200.00")
                )
        );

        assertEquals("Insufficient wallet balance", exception.getMessage());

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void debitWallet_invalidAmount_throwsException() {

        Long userId = 101L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(userId, BigDecimal.ZERO)
        );

        assertEquals(
                "Debit amount must be greater than zero",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void debitWallet_invalidDecimalPlaces_throwsException() {

        Long userId = 101L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("10.123")
                )
        );

        assertEquals(
                "Debit amount can have maximum 2 decimal places",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void debitWallet_walletNotFound_throwsException() {

        Long userId = 999L;

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("100.00")
                )
        );

        assertEquals(
                "Wallet not found for user: 999",
                exception.getMessage()
        );

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    void getTransactionHistory_success() {

        Long userId = 101L;
        PageRequest pageable = PageRequest.of(0, 10);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal("500.00"));
        transaction.setType(TransactionType.CREDIT);
        transaction.setStatus("SUCCESS");

        Page<WalletTransaction> expectedPage =
                new PageImpl<>(java.util.List.of(transaction), pageable, 1);

        when(walletTransactionRepository.findByUserId(userId, pageable))
                .thenReturn(expectedPage);

        Page<WalletTransaction> result =
                walletService.getTransactionHistory(userId, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());
        assertEquals(userId, result.getContent().get(0).getUserId());

        verify(walletTransactionRepository).findByUserId(userId, pageable);
    }

    @Test
    void getTransactionHistory_invalidUserId_throwsException() {

        Long userId = -1L;
        PageRequest pageable = PageRequest.of(0, 10);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.getTransactionHistory(userId, pageable)
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletTransactionRepository, never())
                .findByUserId(anyLong(), any());
    }

    @Test
    void getTransactionHistory_paginationParametersPassedToRepository() {

        Long userId = 101L;
        PageRequest pageable = PageRequest.of(1, 5);

        Page<WalletTransaction> emptyPage =
                Page.empty(pageable);

        when(walletTransactionRepository.findByUserId(userId, pageable))
                .thenReturn(emptyPage);

        Page<WalletTransaction> result =
                walletService.getTransactionHistory(userId, pageable);

        assertNotNull(result);
        assertEquals(1, result.getNumber());
        assertEquals(5, result.getSize());
        assertTrue(result.isEmpty());

        verify(walletTransactionRepository).findByUserId(userId, pageable);
    }


    @Test
    void getWalletByUserId_invalidUserId_throwsException() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.getWalletByUserId(-1L)
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletRepository, never()).findByUserId(anyLong());
    }

    @Test
    void debitWallet_invalidUserId_throwsException() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(
                        -1L,
                        new BigDecimal("100.00")
                )
        );

        assertEquals("Invalid user ID", exception.getMessage());

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
        verify(walletTransactionRepository, never())
                .save(any(WalletTransaction.class));
    }

    @Test
    void debitWallet_nullAmount_throwsException() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(101L, null)
        );

        assertEquals(
                "Debit amount must be greater than zero",
                exception.getMessage()
        );

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
        verify(walletTransactionRepository, never())
                .save(any(WalletTransaction.class));
    }

    @Test
    void debitWallet_invalidCurrency_throwsException() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(
                        101L,
                        new BigDecimal("100.00"),
                        "inr"
                )
        );

        assertEquals("Invalid currency", exception.getMessage());

        verify(walletRepository, never()).findByUserIdForUpdate(anyLong());
        verify(walletRepository, never()).save(any(Wallet.class));
        verify(walletTransactionRepository, never())
                .save(any(WalletTransaction.class));
    }

    @Test
    void debitWallet_currencyMismatch_throwsException() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("1000.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("100.00"),
                        "USD"
                )
        );

        assertEquals(
                "Currency does not match wallet currency",
                exception.getMessage()
        );

        assertEquals(new BigDecimal("1000.00"), wallet.getBalance());

        verify(walletRepository).findByUserIdForUpdate(userId);
        verify(walletRepository, never()).save(any(Wallet.class));
        verify(walletTransactionRepository, never())
                .save(any(WalletTransaction.class));
    }

    @Test
    void debitWallet_exactBalance_debitsSuccessfullyToZero() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("500.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.debitWallet(
                userId,
                new BigDecimal("500.00"),
                "INR"
        );

        assertEquals(0, BigDecimal.ZERO.compareTo(result.getBalance()));

        verify(walletRepository).save(wallet);
        verify(walletTransactionRepository).save(
                argThat(transaction ->
                        transaction.getUserId().equals(userId)
                                && transaction.getType() == TransactionType.DEBIT
                                && transaction.getAmount().compareTo(
                                new BigDecimal("500.00")) == 0
                                && transaction.getBalanceAfter().compareTo(
                                BigDecimal.ZERO) == 0
                                && transaction.getStatus().equals("SUCCESS")
                )
        );
    }

    @Test
    void debitWallet_insufficientBalance_doesNotSaveLedgerTransaction() {

        Long userId = 101L;

        Wallet wallet = new Wallet(
                userId,
                new BigDecimal("100.00"),
                "INR"
        );

        when(walletRepository.findByUserIdForUpdate(userId))
                .thenReturn(Optional.of(wallet));

        assertThrows(
                InsufficientBalanceException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("200.00"),
                        "INR"
                )
        );

        assertEquals(new BigDecimal("100.00"), wallet.getBalance());

        verify(walletRepository, never()).save(any(Wallet.class));
        verify(walletTransactionRepository, never())
                .save(any(WalletTransaction.class));
    }

}
