package com.payflow.wallet.service;

import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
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
                .orElseThrow(() -> new IllegalStateException(
                        "Wallet not found for user: " + userId
                ));
    }

    @Transactional
        public Wallet creditWallet (Long userId, BigDecimal amount){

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
                            .orElseThrow(() -> new IllegalStateException(
                                    "Wallet not found for user: " + userId
                            ));

            wallet.setBalance(wallet.getBalance().add(amount));

            return walletRepository.save(wallet);
        }
    }
