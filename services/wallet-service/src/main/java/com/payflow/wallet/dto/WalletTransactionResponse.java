package com.payflow.wallet.dto;

import com.payflow.wallet.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record WalletTransactionResponse(
        Long id,
        Long walletId,
        UUID publicUserId,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String status,
        String description,
        LocalDateTime createdAt
) {
}