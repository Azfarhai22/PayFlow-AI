package com.payflow.payment.service;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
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
            adapterRegistry.getRequiredAdapter(payment.getPaymentMethod())
                    .debit(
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

        } catch (WalletOutcomeUnknownException exception) {
            log.warn(
                    "Payment outcome unknown for payment: {}. Scheduling recovery.",
                    paymentReference,
                    exception
            );

            paymentService.rescheduleRecovery(
                    paymentReference,
                    workerId,
                    exception.getMessage()
            );
            return;

        } catch (RuntimeException exception) {
            log.error(
                    "Payment recovery adapter failed for reference: {}",
                    paymentReference,
                    exception
            );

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
