package com.payflow.wallet.controller;

import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.service.WalletService;
import io.jsonwebtoken.Claims;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@RestController
@RequestMapping("/internal/v1/wallets")
public class InternalWalletController {

    private final WalletService walletService;
    private final IdempotencyService idempotencyService;

    public InternalWalletController(
            WalletService walletService,
            IdempotencyService idempotencyService
    ) {
        this.walletService = walletService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping("/{userId}/debit")
    public Wallet debitWallet(
            @AuthenticationPrincipal Claims claims,
            @PathVariable Long userId,
            @RequestParam
            @DecimalMin(value = "0.01")
            @Digits(integer = 17, fraction = 2)
            BigDecimal amount,
            @RequestParam String currency,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        if (claims == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Service authentication required"
            );
        }

        Long tokenUserId = claims.get("userId", Long.class);
        String paymentReference = claims.get("paymentReference", String.class);
        String tokenAmount = claims.get("amount", String.class);
        String tokenCurrency = claims.get("currency", String.class);

        if (tokenUserId == null
                || !tokenUserId.equals(userId)
                || paymentReference == null
                || !paymentReference.equals(idempotencyKey)
                || tokenAmount == null
                || new BigDecimal(tokenAmount).compareTo(amount) != 0
                || tokenCurrency == null
                || !tokenCurrency.equals(currency)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Service token claims do not match debit request"
            );
        }

        String requestHash = idempotencyService.generateRequestHash(
                "DEBIT",
                userId,
                amount,
                currency
        );

        return idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> walletService.debitWallet(userId, amount, currency),
                Wallet.class
        );
    }
}