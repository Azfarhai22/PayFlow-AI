package com.payflow.wallet.controller;

import com.payflow.wallet.dto.CreateWalletRequest;
import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.service.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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
            @Valid @RequestBody CreateWalletRequest request) {

        Wallet wallet = walletService.createWallet(request.getUserId());

        return mapToResponse(wallet);
    }

    @GetMapping("/{userId}")
    public WalletResponse getWallet(@PathVariable Long userId) {

        Wallet wallet = walletService.getWalletByUserId(userId);

        return mapToResponse(wallet);
    }

    @PostMapping("/{userId}/credit")
    public WalletResponse creditWallet(
            @PathVariable Long userId,
            @RequestParam
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            @Digits(integer = 17, fraction = 2,
                    message = "Amount can have maximum 2 decimal places")
            BigDecimal amount)
    {

        Wallet wallet = walletService.creditWallet(userId, amount);

        return mapToResponse(wallet);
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

