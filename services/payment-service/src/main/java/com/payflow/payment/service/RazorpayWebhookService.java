package com.payflow.payment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
public class RazorpayWebhookService {

    private final ObjectMapper objectMapper;
    private final RazorpayWebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;
    private final RazorpayClient razorpayClient;
    private final PaymentService paymentService;

    public RazorpayWebhookService(
            ObjectMapper objectMapper,
            RazorpayWebhookEventRepository webhookEventRepository,
            PaymentRepository paymentRepository,
            RazorpayClient razorpayClient,
            PaymentService paymentService
    ) {
        this.objectMapper = objectMapper;
        this.webhookEventRepository = webhookEventRepository;
        this.paymentRepository = paymentRepository;
        this.razorpayClient = razorpayClient;
        this.paymentService = paymentService;
    }

    @Transactional
    public void processWebhook(String eventId, String rawBody) {

        if (eventId == null || eventId.isBlank()
                || eventId.length() > 150) {
            throw new IllegalArgumentException("Invalid webhook event ID");
        }

        if (rawBody == null || rawBody.isBlank()) {
            throw new IllegalArgumentException("Webhook body is required");
        }

        JsonNode root;

        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Invalid webhook JSON", exception);
        }

        String eventType = root.path("event").asText(null);

        if (eventType == null || eventType.isBlank()
                || eventType.length() > 100) {
            throw new IllegalArgumentException("Invalid webhook event type");
        }

        int inserted = webhookEventRepository.insertIfAbsent(
                eventId,
                eventType
        );

        if (inserted == 0) {
            return;
        }

        if (!eventType.equals("payment.captured")
                && !eventType.equals("payment.failed")) {
            return;
        }

        JsonNode paymentNode = root.path("payload")
                .path("payment")
                .path("entity");

        String providerPaymentId = paymentNode.path("id").asText(null);
        String providerOrderId = paymentNode.path("order_id").asText(null);

        if (providerPaymentId == null || providerPaymentId.isBlank()
                || providerOrderId == null || providerOrderId.isBlank()) {
            throw new IllegalArgumentException(
                    "Webhook payment or order ID is missing");
        }

        Payment payment = paymentRepository
                .findWithOptimisticLockByProviderReference(providerOrderId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found for Razorpay order"));

        if (payment.getPaymentMethod() != PaymentMethod.UPI) {
            throw new IllegalArgumentException("Unsupported payment method");
        }

        if (payment.getStatus() != PaymentStatus.PROCESSING) {
            return;
        }

        RazorpayClient.RazorpayPaymentResponse providerPayment =
                razorpayClient.fetchPayment(providerPaymentId);

        validatePaymentDetails(
                payment,
                providerPayment,
                providerPaymentId,
                providerOrderId
        );

        if (eventType.equals("payment.captured")) {

            if ("captured".equalsIgnoreCase(providerPayment.status())) {
                completePayment(
                        payment,
                        providerOrderId,
                        providerPaymentId,
                        PaymentStatus.SUCCESS
                );
            }

            return;
        }

        if (!"failed".equalsIgnoreCase(providerPayment.status())) {
            return;
        }

        handleFailedPayment(
                payment,
                providerOrderId,
                providerPaymentId
        );
    }

    private void handleFailedPayment(
            Payment payment,
            String providerOrderId,
            String failedPaymentId
    ) {

        RazorpayClient.RazorpayOrderPaymentsResponse orderPayments =
                razorpayClient.fetchPaymentsForOrder(providerOrderId);

        List<RazorpayClient.RazorpayPaymentResponse> attempts =
                orderPayments.items();

        if (attempts.isEmpty()) {
            return;
        }

        for (RazorpayClient.RazorpayPaymentResponse attempt : attempts) {

            if (!providerOrderId.equals(attempt.orderId())) {
                throw new IllegalArgumentException(
                        "Razorpay order payment details do not match");
            }

            validateAmountAndCurrency(payment, attempt);
        }

        RazorpayClient.RazorpayPaymentResponse capturedPayment =
                attempts.stream()
                        .filter(attempt ->
                                "captured".equalsIgnoreCase(attempt.status()))
                        .findFirst()
                        .orElse(null);

        if (capturedPayment != null) {
            completePayment(
                    payment,
                    providerOrderId,
                    capturedPayment.id(),
                    PaymentStatus.SUCCESS
            );
            return;
        }

        boolean allFailed = attempts.stream()
                .allMatch(attempt ->
                        "failed".equalsIgnoreCase(attempt.status()));

        if (allFailed) {
            completePayment(
                    payment,
                    providerOrderId,
                    failedPaymentId,
                    PaymentStatus.FAILED
            );
        }
    }

    private void validatePaymentDetails(
            Payment payment,
            RazorpayClient.RazorpayPaymentResponse providerPayment,
            String expectedPaymentId,
            String expectedOrderId
    ) {

        if (providerPayment == null
                || !expectedPaymentId.equals(providerPayment.id())
                || !expectedOrderId.equals(providerPayment.orderId())) {
            throw new IllegalArgumentException(
                    "Razorpay payment details do not match");
        }

        validateAmountAndCurrency(payment, providerPayment);
    }

    private void validateAmountAndCurrency(
            Payment payment,
            RazorpayClient.RazorpayPaymentResponse providerPayment
    ) {

        long expectedAmount = payment.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (providerPayment.amount() == null
                || providerPayment.amount() != expectedAmount
                || !payment.getCurrency().equals(providerPayment.currency())) {
            throw new IllegalArgumentException(
                    "Razorpay payment amount or currency mismatch");
        }
    }

    private void completePayment(
            Payment payment,
            String providerOrderId,
            String providerPaymentId,
            PaymentStatus finalStatus
    ) {

        paymentService.saveProviderPaymentId(
                payment.getPaymentReference(),
                providerOrderId,
                providerPaymentId
        );

        paymentService.updatePaymentStatus(
                payment.getPaymentReference(),
                finalStatus
        );
    }
}