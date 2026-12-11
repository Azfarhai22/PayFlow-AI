
package com.payflow.payment.service;

import com.payflow.payment.client.WalletClient;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentRecoveryWorker {

    private final PaymentService paymentService;
    private final WalletClient walletClient;

    public PaymentRecoveryWorker(
            PaymentService paymentService,
            WalletClient walletClient
    ) {
        this.paymentService = paymentService;
        this.walletClient = walletClient;
    }

    @Scheduled(fixedDelay = 15000)
    public void recoverPayments() {
        String workerId = UUID.randomUUID().toString();

        var candidates = paymentService.findRecoveryCandidates();

        for (String paymentReference : candidates) {
            try {
                boolean claimed = paymentService.claimPaymentForRecovery(
                        paymentReference,
                        workerId
                );

                if (claimed) {
                    processPayment(paymentReference, workerId);
                }

            } catch (RuntimeException exception) {
                // Lease expiry allows another worker to retry if processing fails.
            }
        }
    }

    private void processPayment(
            String paymentReference,
            String workerId
    ) {
        Payment payment = paymentService.getClaimedPaymentForRecovery(
                paymentReference,
                workerId
        );

        try {
            walletClient.debit(
                    payment.getUserId(),
                    payment.getAmount(),
                    payment.getCurrency(),
                    payment.getPaymentReference()
            );

        } catch (WalletDebitRejectedException exception) {
            paymentService.completeRecovery(
                    paymentReference,
                    workerId,
                    PaymentStatus.FAILED
            );
            return;

        } catch (RuntimeException exception) {
            paymentService.rescheduleRecovery(
                    paymentReference,
                    workerId,
                    exception.getMessage()
            );
            return;
        }

        paymentService.completeRecovery(
                paymentReference,
                workerId,
                PaymentStatus.SUCCESS
        );
    }
}