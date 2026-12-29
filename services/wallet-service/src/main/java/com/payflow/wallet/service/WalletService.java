package com.payflow.wallet.service;

import com.payflow.wallet.entity.TransactionType;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.exception.InsufficientBalanceException;
import com.payflow.wallet.exception.WalletNotFoundException;
import com.payflow.wallet.repository.WalletRepository;
import com.payflow.wallet.repository.WalletTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;

    public WalletService(
            WalletRepository walletRepository,
            WalletTransactionRepository walletTransactionRepository
    ) {
        this.walletRepository = walletRepository;
        this.walletTransactionRepository = walletTransactionRepository;
    }

    @Transactional
    public Wallet createWallet(Long userId) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        if (walletRepository.existsByUserId(userId)) {
            throw new IllegalStateException(
                    "Wallet already exists for user: " + userId
            );
        }

        Wallet wallet = new Wallet(
                userId,
                BigDecimal.ZERO,
                "INR"
        );

        return walletRepository.save(wallet);
    }

    public Wallet getWalletByUserId(Long userId) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        return walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Wallet not found for user: " + userId
                ));
    }

    @Transactional
    public Wallet creditWallet(Long userId, BigDecimal amount) {
        return creditWallet(userId, amount, "Wallet credited successfully");
    }

    @Transactional
    public Wallet creditWallet(Long userId, BigDecimal amount, String description) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Credit amount must be greater than zero"
            );
        }

        if (amount.scale() > 2) {
            throw new IllegalArgumentException(
                    "Credit amount can have maximum 2 decimal places"
            );
        }

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Wallet not found for user: " + userId
                ));

        wallet.setBalance(wallet.getBalance().add(amount));

        Wallet savedWallet = walletRepository.save(wallet);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(savedWallet.getId());
        transaction.setUserId(userId);
        transaction.setType(TransactionType.CREDIT);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(savedWallet.getBalance());
        transaction.setStatus("SUCCESS");
        transaction.setDescription(description);

        walletTransactionRepository.save(transaction);

        return savedWallet;
    }

    @Transactional
    public Wallet debitWallet(Long userId, BigDecimal amount) {
        return debitWallet(userId, amount, "INR");
    }

    @Transactional
    public Wallet debitWallet(
            Long userId,
            BigDecimal amount,
            String currency
    ) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Debit amount must be greater than zero"
            );
        }

        if (amount.scale() > 2) {
            throw new IllegalArgumentException(
                    "Debit amount can have maximum 2 decimal places"
            );
        }

        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency");
        }

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new WalletNotFoundException(
                        "Wallet not found for user: " + userId
                ));

        if (!wallet.getCurrency().equals(currency)) {
            throw new IllegalArgumentException(
                    "Currency does not match wallet currency"
            );
        }

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient wallet balance");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));

        Wallet savedWallet = walletRepository.save(wallet);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(savedWallet.getId());
        transaction.setUserId(userId);
        transaction.setType(TransactionType.DEBIT);
        transaction.setAmount(amount);
        transaction.setBalanceAfter(savedWallet.getBalance());
        transaction.setStatus("SUCCESS");
        transaction.setDescription("Wallet debited successfully");

        walletTransactionRepository.save(transaction);

        return savedWallet;
    }

    @Transactional(readOnly = true)
    public Page<WalletTransaction> getTransactionHistory(
            Long userId,
            Pageable pageable
    ) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }

        return walletTransactionRepository.findByUserId(userId, pageable);
    }
}
