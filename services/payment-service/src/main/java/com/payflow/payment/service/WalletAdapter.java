package com.payflow.payment.service;

import com.payflow.payment.client.WalletClient;
import com.payflow.payment.entity.PaymentMethod;
import org.springframework.stereotype.Component;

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
    public PaymentInitiationResult initiate(
            PaymentInitiationRequest request
    ) {
        walletClient.debit(
                request.userId(),
                request.amount(),
                request.currency(),
                request.paymentReference()
        );

        return new PaymentInitiationResult(
                PaymentInitiationOutcome.COMPLETED,
                request.paymentReference(),
                null
        );
    }

    @Override
    public PaymentProviderStatus verifyStatus(String providerReference) {
        // Wallet debit is synchronous. No separate status API exists yet.
        return PaymentProviderStatus.UNKNOWN;
    }
}