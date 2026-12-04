package com.payflow.wallet.dto;

import com.payflow.wallet.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WalletTransactionResponse (
        Long id,
        Long walletId,
        Long userId,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String status,
        String description,
        LocalDateTime createdAt

){
}
