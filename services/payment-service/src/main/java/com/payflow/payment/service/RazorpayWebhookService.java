package com.payflow.payment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.payment.client.RazorpayClient;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class RazorpayWebhookService {
    private final ObjectMapper objectMapper;
    private final RazorpayClient razorpayClient;
    private final RazorpayWebhookTransactionService transactionService;

    public RazorpayWebhookService(ObjectMapper objectMapper, RazorpayClient razorpayClient,
                                  RazorpayWebhookTransactionService transactionService) {
        this.objectMapper = objectMapper;
        this.razorpayClient = razorpayClient;
        this.transactionService = transactionService;
    }

    public void processWebhook(String eventId, String rawBody) {
        if (eventId == null || eventId.isBlank() || eventId.length() > 150) {
            throw new IllegalArgumentException("Invalid webhook event ID");
        }
        if (rawBody == null || rawBody.isBlank()) {
            throw new IllegalArgumentException("Webhook body is required");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid webhook JSON", exception);
        }

        String eventType = root.path("event").asText(null);
        if (eventType == null || eventType.isBlank() || eventType.length() > 100) {
            throw new IllegalArgumentException("Invalid webhook event type");
        }

        if (!"payment.captured".equals(eventType) && !"payment.failed".equals(eventType)) {
            transactionService.recordUnsupportedEvent(eventId, eventType);
            return;
        }

        JsonNode paymentNode = root.path("payload").path("payment").path("entity");
        String providerPaymentId = paymentNode.path("id").asText(null);
        String providerOrderId = paymentNode.path("order_id").asText(null);
        if (providerPaymentId == null || providerPaymentId.isBlank()
                || providerOrderId == null || providerOrderId.isBlank()) {
            throw new IllegalArgumentException("Webhook payment or order ID is missing");
        }

        // External provider calls intentionally happen before the database transaction.
        RazorpayClient.RazorpayPaymentResponse providerPayment =
                razorpayClient.fetchPayment(providerPaymentId);
        List<RazorpayClient.RazorpayPaymentResponse> attempts = List.of();

        if ("payment.failed".equals(eventType) && providerPayment != null
                && "failed".equalsIgnoreCase(providerPayment.status())) {
            attempts = razorpayClient.fetchPaymentsForOrder(providerOrderId).items();
        }

        transactionService.processVerifiedWebhook(eventId, eventType, providerOrderId,
                providerPaymentId, providerPayment, attempts);
    }
}
