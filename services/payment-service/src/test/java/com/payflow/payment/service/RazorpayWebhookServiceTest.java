package com.payflow.payment.service;

import tools.jackson.databind.json.JsonMapper;
import com.payflow.payment.client.RazorpayClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RazorpayWebhookServiceTest {
    @Mock private RazorpayClient razorpayClient;
    @Mock private RazorpayWebhookTransactionService transactionService;
    private RazorpayWebhookService webhookService;
    private static final String EVENT_ID = "evt_123";
    private static final String ORDER_ID = "order_123";
    private static final String PAYMENT_ID = "pay_123";

    @BeforeEach void setUp() {
        webhookService = new RazorpayWebhookService(
                JsonMapper.builder().build(), razorpayClient, transactionService);
    }

    private String body(String event) {
        return """
                {"event":"%s","payload":{"payment":{"entity":{"id":"%s","order_id":"%s"}}}}
                """.formatted(event, PAYMENT_ID, ORDER_ID);
    }

    @Test void capturedEventFetchesProviderBeforeTransaction() {
        var provider = new RazorpayClient.RazorpayPaymentResponse(
                PAYMENT_ID, ORDER_ID, "captured", 50000L, "INR");
        when(razorpayClient.fetchPayment(PAYMENT_ID)).thenReturn(provider);
        webhookService.processWebhook(EVENT_ID, body("payment.captured"));
        verify(transactionService).processVerifiedWebhook(
                EVENT_ID, "payment.captured", ORDER_ID, PAYMENT_ID, provider, null);
        verify(razorpayClient, never()).fetchPaymentsForOrder(anyString());
    }

    @Test void failedEventFetchesOrderAttemptsBeforeTransaction() {
        var provider = new RazorpayClient.RazorpayPaymentResponse(
                PAYMENT_ID, ORDER_ID, "failed", 50000L, "INR");
        var attempts = new RazorpayClient.RazorpayOrderPaymentsResponse(
                1, List.of(provider));
        when(razorpayClient.fetchPayment(PAYMENT_ID)).thenReturn(provider);
        when(razorpayClient.fetchPaymentsForOrder(ORDER_ID)).thenReturn(attempts);
        webhookService.processWebhook(EVENT_ID, body("payment.failed"));
        verify(transactionService).processVerifiedWebhook(
                EVENT_ID, "payment.failed", ORDER_ID, PAYMENT_ID, provider, attempts);
    }

    @Test void unsupportedEventIsRecordedWithoutProviderCall() {
        webhookService.processWebhook(EVENT_ID, "{\"event\":\"order.paid\"}");
        verify(transactionService).recordUnsupportedEvent(EVENT_ID, "order.paid");
        verifyNoInteractions(razorpayClient);
    }

    @Test void rejectsInvalidEventId() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> webhookService.processWebhook(" ", body("payment.captured")));
        verifyNoInteractions(razorpayClient, transactionService);
    }
}
