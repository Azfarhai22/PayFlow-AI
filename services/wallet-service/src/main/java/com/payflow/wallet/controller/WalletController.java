package com.payflow.wallet.controller;

import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.dto.WalletTransactionResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.security.AuthenticatedUser;
import com.payflow.wallet.service.WalletService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;
    private final IdempotencyService idempotencyService;
    private final boolean demoFundingEnabled;

    public WalletController(WalletService walletService,
                            IdempotencyService idempotencyService,
                            @Value("${payflow.demo-funding.enabled:false}") boolean demoFundingEnabled) {
        this.walletService = walletService;
        this.idempotencyService = idempotencyService;
        this.demoFundingEnabled = demoFundingEnabled;
    }

    @PostMapping("/me")
    public WalletResponse createWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        Wallet wallet = walletService.createWallet(authenticatedUser.userId());
        return mapToResponse(wallet, authenticatedUser.publicUserId());
    }

    @GetMapping("/me")
    public WalletResponse getWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        Wallet wallet = walletService.getWalletByUserId(authenticatedUser.userId());
        return mapToResponse(wallet, authenticatedUser.publicUserId());
    }

    @PostMapping("/me/credit")
    public WalletResponse creditWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key is required")
            @Size(max = 255, message = "Idempotency-Key cannot exceed 255 characters")
            String idempotencyKey) {
        Long userId = authenticatedUser.userId();
        UUID publicUserId = authenticatedUser.publicUserId();

        String requestHash = idempotencyService.generateRequestHash(
                "CREDIT", userId, amount, "INR");

        return idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> mapToResponse(walletService.creditWallet(userId, amount), publicUserId),
                WalletResponse.class);
    }

    @PostMapping("/me/demo-funding")
    public WalletResponse fundDemoWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam
            @DecimalMin(value = "1.00", message = "Demo funding amount must be at least 1 INR")
            @jakarta.validation.constraints.DecimalMax(value = "10000.00",
                    message = "Demo funding amount cannot exceed 10000 INR")
            @Digits(integer = 5, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key is required")
            @Size(max = 255, message = "Idempotency-Key cannot exceed 255 characters")
            String idempotencyKey) {
        if (!demoFundingEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        Long userId = authenticatedUser.userId();
        UUID publicUserId = authenticatedUser.publicUserId();
        String requestHash = idempotencyService.generateRequestHash(
                "DEMO_FUND", userId, amount, "INR");

        return idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> mapToResponse(
                        walletService.creditWallet(
                                userId, amount, "Sandbox demo funding"),
                        publicUserId),
                WalletResponse.class);
    }

    @PostMapping("/me/debit")
    public WalletResponse debitWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount,
            @RequestParam
            @NotBlank(message = "Currency is required")
            @Pattern(regexp = "[A-Z]{3}", message = "Invalid currency format")
            String currency,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key is required")
            @Size(max = 255, message = "Idempotency-Key cannot exceed 255 characters")
            String idempotencyKey) {
        Long userId = authenticatedUser.userId();
        UUID publicUserId = authenticatedUser.publicUserId();

        String requestHash = idempotencyService.generateRequestHash(
                "DEBIT", userId, amount, currency);

        return idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> mapToResponse(
                        walletService.debitWallet(userId, amount, currency),
                        publicUserId),
                WalletResponse.class);
    }

    @GetMapping("/me/transactions")
    public Page<WalletTransactionResponse> getTransactionHistory(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Invalid pagination parameters");
        }

        Pageable pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<WalletTransaction> transactions = walletService.getTransactionHistory(
                authenticatedUser.userId(), pageable);

        return transactions.map(transaction -> new WalletTransactionResponse(
                transaction.getId(),
                transaction.getWalletId(),
                authenticatedUser.publicUserId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getBalanceAfter(),
                transaction.getStatus(),
                transaction.getDescription(),
                transaction.getCreatedAt()));
    }

    private WalletResponse mapToResponse(Wallet wallet, UUID publicUserId) {
        return new WalletResponse(
                wallet.getId(),
                publicUserId,
                wallet.getBalance(),
                wallet.getCurrency(),
                wallet.getCreatedAt());
    }
}