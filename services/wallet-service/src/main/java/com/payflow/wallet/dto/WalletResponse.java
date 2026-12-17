package com.payflow.wallet.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class WalletResponse {

    private Long walletId;
    private UUID publicUserId;
    private BigDecimal balance;
    private String currency;
    private LocalDateTime createdAt;

    public WalletResponse(Long walletId, UUID publicUserId, BigDecimal balance,
                          String currency, LocalDateTime createdAt) {
        this.walletId = walletId;
        this.publicUserId = publicUserId;
        this.balance = balance;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public Long getWalletId() { return walletId; }
    public void setWalletId(Long walletId) { this.walletId = walletId; }
    public UUID getPublicUserId() { return publicUserId; }
    public void setPublicUserId(UUID publicUserId) { this.publicUserId = publicUserId; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}