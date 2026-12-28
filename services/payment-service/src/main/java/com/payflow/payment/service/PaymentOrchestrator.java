package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(PaymentOrchestrator.class);

    private final PaymentService paymentService;
    private final PaymentAdapterRegistry adapterRegistry;

    public PaymentOrchestrator(
            PaymentService paymentService,
            PaymentAdapterRegistry adapterRegistry
    ) {
        this.paymentService = paymentService;
        this.adapterRegistry = adapterRegistry;
    }

    public Payment initiatePayment(
            Long userId,
            PaymentRequest request,
            String idempotencyKey
    ) {
        PaymentMethod paymentMethod = request == null
                ? PaymentMethod.WALLET
                : request.paymentMethod();

        PaymentAdapter adapter =
                adapterRegistry.getRequiredAdapter(paymentMethod);

        Payment payment = paymentService.createPayment(
                userId,
                request,
                idempotencyKey
        );

        if (payment.getStatus() == PaymentStatus.SUCCESS
                || payment.getStatus() == PaymentStatus.FAILED
                || payment.getStatus() == PaymentStatus.REQUIRES_RECONCILIATION) {
            return payment;
        }

        // Never create a second Razorpay order for an existing processing payment.
        if (payment.getStatus() == PaymentStatus.PROCESSING
                && payment.getPaymentMethod() != PaymentMethod.WALLET) {
            return paymentService.getPaymentByReference(
                    payment.getPaymentReference(),
                    userId
            );
        }

        if (payment.getStatus() == PaymentStatus.PENDING) {
            paymentService.updatePaymentStatus(
                    payment.getPaymentReference(),
                    PaymentStatus.PROCESSING
            );
        }

        try {
            PaymentInitiationResult result = adapter.initiate(
                    new PaymentInitiationRequest(
                            userId,
                            payment.getAmount(),
                            payment.getCurrency(),
                            payment.getPaymentReference()
                    )
            );

            if (result == null || result.outcome() == null) {
                throw new IllegalStateException(
                        "Payment adapter returned no initiation outcome"
                );
            }

            if (result.providerReference() != null
                    && !result.providerReference().isBlank()) {
                paymentService.saveProviderReference(
                        payment.getPaymentReference(),
                        result.providerReference()
                );
            }

            if (result.outcome() == PaymentInitiationOutcome.COMPLETED) {
                paymentService.updatePaymentStatus(
                        payment.getPaymentReference(),
                        PaymentStatus.SUCCESS
                );
            }

            // CUSTOMER_ACTION_REQUIRED and PROCESSING remain PROCESSING.
            // Razorpay webhook/status verification will confirm final outcome.

        } catch (WalletDebitRejectedException exception) {
            paymentService.updatePaymentStatus(
                    payment.getPaymentReference(),
                    PaymentStatus.FAILED
            );

        } catch (WalletOutcomeUnknownException exception) {
            // Keep payment in PROCESSING for idempotent wallet recovery.
        } catch (RuntimeException exception) {
            log.error(
                    "Payment initiation failed for reference: {} using method: {}",
                    payment.getPaymentReference(),
                    paymentMethod,
                    exception
            );
            throw exception;
        }

        return paymentService.getPaymentByReference(
                payment.getPaymentReference(),
                userId
        );
    }
}