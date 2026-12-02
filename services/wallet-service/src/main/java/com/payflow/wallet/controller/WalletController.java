
package com.payflow.wallet.controller;

import com.payflow.wallet.dto.CreateWalletRequest;
import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.service.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping
    public WalletResponse createWallet(
            @AuthenticationPrincipal Long authenticatedUserId,
            @Valid @RequestBody CreateWalletRequest request) {

        validateOwnership(authenticatedUserId, request.getUserId());

        Wallet wallet = walletService.createWallet(authenticatedUserId);

        return mapToResponse(wallet);
    }

    @GetMapping("/{userId}")
    public WalletResponse getWallet(
            @AuthenticationPrincipal Long authenticatedUserId,
            @PathVariable Long userId) {

        validateOwnership(authenticatedUserId, userId);

        Wallet wallet = walletService.getWalletByUserId(userId);

        return mapToResponse(wallet);
    }

    @PostMapping("/{userId}/credit")
    public WalletResponse creditWallet(
            @AuthenticationPrincipal Long authenticatedUserId,
            @PathVariable Long userId,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount) {

        validateOwnership(authenticatedUserId, userId);

        Wallet wallet = walletService.creditWallet(userId, amount);

        return mapToResponse(wallet);
    }

    @PostMapping("/{userId}/debit")
    public WalletResponse debitWallet(
            @AuthenticationPrincipal Long authenticatedUserId,
            @PathVariable Long userId,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
            message = "Amount can have maximum 2 decimal places")
            BigDecimal amount){

        validateOwnership(authenticatedUserId, userId);

        Wallet wallet = walletService.debitWallet(userId, amount);

        return mapToResponse(wallet);
    }

    private void validateOwnership(Long authenticatedUserId, Long requestedUserId) {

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
