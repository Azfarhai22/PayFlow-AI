
package com.payflow.payment.service;

import com.payflow.payment.client.WalletClient;
import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import org.springframework.stereotype.Service;

@Service
public class PaymentOrchestrator {

    private final PaymentService paymentService;
    private final WalletClient walletClient;

    public PaymentOrchestrator(
            PaymentService paymentService,
            WalletClient walletClient
    ) {
        this.paymentService = paymentService;
        this.walletClient = walletClient;
    }

    public Payment initiatePayment(
            Long userId,
            PaymentRequest request,
            String idempotencyKey
    ) {
        if (request != null && request.paymentMethod() != PaymentMethod.WALLET) {
            throw new UnsupportedOperationException(
                    "Payment method " + request.paymentMethod()
                            + " is not enabled yet"
            );
        }

        Payment payment = paymentService.createPayment(
                userId,
                request,
                idempotencyKey
        );

        if (payment.getStatus() == PaymentStatus.SUCCESS
                || payment.getStatus() == PaymentStatus.FAILED) {
            return payment;
        }

        if (payment.getStatus() == PaymentStatus.PENDING) {
            paymentService.updatePaymentStatus(
                    payment.getPaymentReference(),
                    PaymentStatus.PROCESSING
            );
        }

        try {
            walletClient.debit(
                    userId,
                    payment.getAmount(),
                    payment.getCurrency(),
                    payment.getPaymentReference()
            );

            paymentService.updatePaymentStatus(
                    payment.getPaymentReference(),
                    PaymentStatus.SUCCESS
            );

        } catch (WalletDebitRejectedException exception) {
            paymentService.updatePaymentStatus(
                    payment.getPaymentReference(),
                    PaymentStatus.FAILED
            );

        } catch (WalletOutcomeUnknownException exception) {
            return paymentService.getPaymentByReference(
                    payment.getPaymentReference(),
                    userId
            );
        }

        return paymentService.getPaymentByReference(
                payment.getPaymentReference(),
                userId
        );
    }
}