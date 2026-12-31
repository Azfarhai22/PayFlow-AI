package com.payflow.payment.service;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.repository.PaymentRepository;
import com.payflow.payment.repository.RazorpayWebhookEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RazorpayWebhookTransactionService {
    private final RazorpayWebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;

    public RazorpayWebhookTransactionService(RazorpayWebhookEventRepository webhookEventRepository,
                                             PaymentRepository paymentRepository,
                                             PaymentService paymentService) {
        this.webhookEventRepository = webhookEventRepository;
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
    }

    @Transactional
    public void recordUnsupportedEvent(String eventId, String eventType) {
        webhookEventRepository.insertIfAbsent(eventId, eventType);
    }

    @Transactional
    public void processVerifiedWebhook(String eventId, String eventType,
            String providerOrderId, String providerPaymentId,
            RazorpayClient.RazorpayPaymentResponse providerPayment,
            RazorpayClient.RazorpayOrderPaymentsResponse attemptsResponse) {
        if (webhookEventRepository.insertIfAbsent(eventId, eventType) == 0) {
            return;
        }

        Payment payment = paymentRepository.findWithOptimisticLockByProviderReference(providerOrderId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found for Razorpay order"));
        if (payment.getPaymentMethod() != PaymentMethod.UPI) {
            throw new IllegalArgumentException("Unsupported payment method");
        }
        boolean acceptsProviderConfirmation =
                payment.getStatus() == PaymentStatus.PROCESSING
                || (payment.getStatus() == PaymentStatus.REQUIRES_RECONCILIATION
                && payment.getPaymentMethod() == PaymentMethod.UPI);
        if (!acceptsProviderConfirmation) {
            return;
        }

        validatePayment(payment, providerPayment, providerPaymentId, providerOrderId);
        if ("payment.captured".equals(eventType)) {
            if ("captured".equalsIgnoreCase(providerPayment.status())) {
                completePayment(payment, providerOrderId, providerPaymentId, PaymentStatus.SUCCESS);
            }
            return;
        }

        if (!"payment.failed".equals(eventType)
                || !"failed".equalsIgnoreCase(providerPayment.status())) {
            return;
        }

        if (!isComplete(attemptsResponse) || attemptsResponse.items().isEmpty()) {
            return;
        }

        List<RazorpayClient.RazorpayPaymentResponse> attempts = attemptsResponse.items();
        for (RazorpayClient.RazorpayPaymentResponse attempt : attempts) {
            if (attempt == null || attempt.id() == null || attempt.id().isBlank()) {
                throw new IllegalArgumentException("Invalid Razorpay order payment attempt");
            }
            validatePayment(payment, attempt, attempt.id(), providerOrderId);
        }

        RazorpayClient.RazorpayPaymentResponse captured = attempts.stream()
                .filter(attempt -> "captured".equalsIgnoreCase(attempt.status()))
                .findFirst().orElse(null);
        if (captured != null) {
            completePayment(payment, providerOrderId, captured.id(), PaymentStatus.SUCCESS);
            return;
        }

        if (attempts.stream().allMatch(
                attempt -> "failed".equalsIgnoreCase(attempt.status()))) {
            completePayment(payment, providerOrderId, providerPaymentId, PaymentStatus.FAILED);
        }
    }

    private boolean isComplete(RazorpayClient.RazorpayOrderPaymentsResponse response) {
        return response != null && response.count() != null && response.count() >= 0
                && response.items() != null && response.count() == response.items().size();
    }

    private void validatePayment(Payment payment,
            RazorpayClient.RazorpayPaymentResponse providerPayment,
            String expectedPaymentId, String expectedOrderId) {
        if (providerPayment == null || providerPayment.id() == null
                || !expectedPaymentId.equals(providerPayment.id())
                || !expectedOrderId.equals(providerPayment.orderId())) {
            throw new IllegalArgumentException("Razorpay payment details do not match");
        }
        long expectedAmount = payment.getAmount().movePointRight(2).longValueExact();
        if (providerPayment.amount() == null || providerPayment.amount() != expectedAmount
                || !payment.getCurrency().equals(providerPayment.currency())) {
            throw new IllegalArgumentException("Razorpay payment amount or currency mismatch");
        }
    }

    private void completePayment(Payment payment, String orderId,
            String providerPaymentId, PaymentStatus finalStatus) {
        paymentService.saveProviderPaymentId(
                payment.getPaymentReference(), orderId, providerPaymentId);
        paymentService.updatePaymentStatus(payment.getPaymentReference(), finalStatus);
    }
}
