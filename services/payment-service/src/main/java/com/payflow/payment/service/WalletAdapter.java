package com.payflow.payment.service;

import com.payflow.payment.client.WalletClient;
import com.payflow.payment.entity.PaymentMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class WalletAdapter implements PaymentAdapter {

    private final WalletClient walletClient;

    public WalletAdapter(WalletClient walletClient) {
        this.walletClient = walletClient;
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.WALLET;
    }

    @Override
    public void debit(
            Long userId,
            BigDecimal amount,
            String currency,
            String paymentReference
    ) {
        walletClient.debit(userId, amount, currency, paymentReference);
    }
}
