
package com.payflow.wallet.controller;

import com.payflow.wallet.dto.CreateWalletRequest;
import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.dto.WalletTransactionResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.entity.WalletTransaction;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.service.WalletService;
import com.payflow.wallet.security.AuthenticatedUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@Validated
@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;
    private final IdempotencyService idempotencyService;

    public WalletController(
            WalletService walletService,
            IdempotencyService idempotencyService
    ) {
        this.walletService = walletService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    public WalletResponse createWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Valid @RequestBody CreateWalletRequest request
    ) {

        Long authenticatedUserId = authenticatedUser.userId();
        validateOwnership(authenticatedUserId, request.getUserId());

        Wallet wallet = walletService.createWallet(authenticatedUserId);

        return mapToResponse(wallet);
    }

    @GetMapping("/{userId}")
    public WalletResponse getWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable Long userId
    ) {

        Long authenticatedUserId = authenticatedUser.userId();
        validateOwnership(authenticatedUserId, userId);

        Wallet wallet = walletService.getWalletByUserId(userId);

        return mapToResponse(wallet);
    }

    @PostMapping("/{userId}/credit")
    public WalletResponse creditWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable Long userId,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount,
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key is required")
            @Size(max = 255, message = "Idempotency-Key cannot exceed 255 characters")
            String idempotencyKey
    ) {

        Long authenticatedUserId = authenticatedUser.userId();
        validateOwnership(authenticatedUserId, userId);

        String requestHash = idempotencyService.generateRequestHash(
                "CREDIT",
                userId,
                amount,
                "INR"
        );

        return idempotencyService.executeIdempotently(
                userId,
                idempotencyKey,
                requestHash,
                () -> mapToResponse(walletService.creditWallet(userId, amount)),
                WalletResponse.class
        );
    }

    @PostMapping("/{userId}/debit")
    public WalletResponse debitWallet(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable Long userId,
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
            String idempotencyKey
    ) {

        Long authenticatedUserId = authenticatedUser.userId();
        validateOwnership(authenticatedUserId, userId);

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
                () -> mapToResponse(
                        walletService.debitWallet(userId, amount, currency)
                ),
                WalletResponse.class
        );
    }

    @GetMapping("/{userId}/transactions")
    public Page<WalletTransactionResponse> getTransactionHistory(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {

        Long authenticatedUserId = authenticatedUser.userId();
        validateOwnership(authenticatedUserId, userId);

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Invalid pagination parameters");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<WalletTransaction> transactions =
                walletService.getTransactionHistory(userId, pageable);

        return transactions.map(transaction ->
                new WalletTransactionResponse(
                        transaction.getId(),
                        transaction.getWalletId(),
                        transaction.getUserId(),
                        transaction.getType(),
                        transaction.getAmount(),
                        transaction.getBalanceAfter(),
                        transaction.getStatus(),
                        transaction.getDescription(),
                        transaction.getCreatedAt()
                )
        );
    }

    private void validateOwnership(
            Long authenticatedUserId,
            Long requestedUserId
    ) {

        if (authenticatedUserId == null ||
                !authenticatedUserId.equals(requestedUserId)) {

            throw new AccessDeniedException(
                    "You are not authorized to access this wallet"
            );
        }
    }

    private WalletResponse mapToResponse(Wallet wallet) {

        return new WalletResponse(
                wallet.getId(),
                wallet.getUserId(),
                wallet.getBalance(),
                wallet.getCurrency(),
                wallet.getCreatedAt()
        );
    }
}
