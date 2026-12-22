package com.payflow.payment.service;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class PaymentRecoveryWorker {

    private final PaymentService paymentService;
    private final PaymentAdapterRegistry adapterRegistry;
    private static final Logger log =
            LoggerFactory.getLogger(PaymentRecoveryWorker.class);

    public PaymentRecoveryWorker(
            PaymentService paymentService,
            PaymentAdapterRegistry adapterRegistry
    ) {
        this.paymentService = paymentService;
        this.adapterRegistry = adapterRegistry;
    }

    @Scheduled(fixedDelay = 15000)
    public void recoverPayments() {
        log.info("Payment recovery scheduler started");

        try {
            var candidates = paymentService.findRecoveryCandidates();

            if (candidates == null) {
                return;
            }

            String workerId = UUID.randomUUID().toString();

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
                    log.error(
                            "Payment recovery failed for reference: {}",
                            paymentReference,
                            exception
                    );
                }
            }

        } catch (RuntimeException exception) {
            log.error(
                    "Payment recovery scheduler execution failed. " +
                            "Next execution will continue as scheduled.",
                    exception
            );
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
            PaymentAdapter adapter = adapterRegistry.getRequiredAdapter(
                    payment.getPaymentMethod()
            );

            if (payment.getPaymentMethod() == PaymentMethod.WALLET) {
                recoverWalletPayment(payment, adapter, workerId);
                return;
            }

            recoverAsynchronousPayment(payment, adapter, workerId);

        } catch (WalletDebitRejectedException exception) {
            paymentService.completeRecovery(
                    paymentReference,
                    workerId,
                    PaymentStatus.FAILED
            );

        } catch (RuntimeException exception) {
            log.error(
                    "Payment recovery failed for reference: {}",
                    paymentReference,
                    exception
            );

            paymentService.rescheduleRecovery(
                    paymentReference,
                    workerId,
                    exception.getMessage()
            );
        }
    }

    private void recoverWalletPayment(
            Payment payment,
            PaymentAdapter adapter,
            String workerId
    ) {
        PaymentInitiationResult result = adapter.initiate(
                new PaymentInitiationRequest(
                        payment.getUserId(),
                        payment.getAmount(),
                        payment.getCurrency(),
                        payment.getPaymentReference()
                )
        );

        if (result != null
                && result.outcome() == PaymentInitiationOutcome.COMPLETED) {
            paymentService.completeRecovery(
                    payment.getPaymentReference(),
                    workerId,
                    PaymentStatus.SUCCESS
            );
            return;
        }

        paymentService.rescheduleRecovery(
                payment.getPaymentReference(),
                workerId,
                "Wallet debit outcome is not confirmed"
        );
    }

    private void recoverAsynchronousPayment(
            Payment payment,
            PaymentAdapter adapter,
            String workerId
    ) {
        String providerReference = payment.getProviderReference();

        if (providerReference == null || providerReference.isBlank()) {
            paymentService.rescheduleRecovery(
                    payment.getPaymentReference(),
                    workerId,
                    "Cannot verify asynchronous payment without provider reference"
            );
            return;
        }

        PaymentProviderStatus providerStatus =
                adapter.verifyStatus(providerReference);

        if (providerStatus == PaymentProviderStatus.SUCCESS) {
            paymentService.completeRecovery(
                    payment.getPaymentReference(),
                    workerId,
                    PaymentStatus.SUCCESS
            );
            return;
        }

        if (providerStatus == PaymentProviderStatus.FAILED) {
            paymentService.completeRecovery(
                    payment.getPaymentReference(),
                    workerId,
                    PaymentStatus.FAILED
            );
            return;
        }

        paymentService.rescheduleRecovery(
                payment.getPaymentReference(),
                workerId,
                "Provider payment status is not final: "
                        + (providerStatus == null ? "UNKNOWN" : providerStatus)
        );
    }
}
