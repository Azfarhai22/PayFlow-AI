package com.payflow.wallet.service;

import com.payflow.wallet.entity.TransactionType;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.repository.WalletRepository;
import com.payflow.wallet.repository.WalletTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.debitWallet(
                        userId,
                        new BigDecimal("200.00")
                )
        );

        assertEquals("Insufficient balance", exception.getMessage());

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



}
