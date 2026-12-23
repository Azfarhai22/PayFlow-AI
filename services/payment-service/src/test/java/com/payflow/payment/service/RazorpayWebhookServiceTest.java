package com.payflow.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.repository.PaymentRepository;
import com.payflow.payment.repository.RazorpayWebhookEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RazorpayWebhookServiceTest {

    @Mock
    private RazorpayWebhookEventRepository webhookEventRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private RazorpayClient razorpayClient;

    @Mock
    private PaymentService paymentService;

    private RazorpayWebhookService webhookService;

    private Payment payment;

    private static final String EVENT_ID = "evt_123";
    private static final String ORDER_ID = "order_123";
    private static final String PAYMENT_ID = "pay_123";
    private static final String PAYMENT_REFERENCE = "PAY-123";

    @BeforeEach
    void setUp() {
            payment = new Payment();
            payment.setPaymentReference(PAYMENT_REFERENCE);
            payment.setUserId(101L);
            payment.setAmount(new BigDecimal("500.00"));
            payment.setCurrency("INR");
            payment.setPaymentMethod(PaymentMethod.UPI);
            payment.setProviderReference(ORDER_ID);
            payment.setStatus(PaymentStatus.PROCESSING);

            webhookService = new RazorpayWebhookService(
                    new ObjectMapper(),
                    webhookEventRepository,
                    paymentRepository,
                    razorpayClient,
                    paymentService
            );
    }

    private String webhookBody(String eventType) {
        return """
            {
              "event": "%s",
              "payload": {
                "payment": {
                  "entity": {
                    "id": "%s",
                    "order_id": "%s"
                  }
                }
              }
            }
            """.formatted(eventType, PAYMENT_ID, ORDER_ID);
    }

    private RazorpayClient.RazorpayPaymentResponse providerPayment(
            String id,
            String orderId,
            String status
    ) {
        return new RazorpayClient.RazorpayPaymentResponse(
                id,
                orderId,
                status,
                50000L,
                "INR"
        );
    }

    private void mockPaymentLookup() {
        when(paymentRepository.findWithOptimisticLockByProviderReference(ORDER_ID))
                .thenReturn(Optional.of(payment));
    }

    @Test
    void shouldMarkPaymentSuccessfulWhenPaymentCaptured() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.captured"))
                .thenReturn(1);

        mockPaymentLookup();

        when(razorpayClient.fetchPayment(PAYMENT_ID))
                .thenReturn(providerPayment(PAYMENT_ID, ORDER_ID, "captured"));

        webhookService.processWebhook(EVENT_ID, webhookBody("payment.captured"));

        verify(paymentService).saveProviderPaymentId(
                PAYMENT_REFERENCE, ORDER_ID, PAYMENT_ID);

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS);
    }

    @Test
    void shouldKeepPaymentProcessingWhenAnotherAttemptIsPending() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.failed"))
                .thenReturn(1);

        mockPaymentLookup();

        when(razorpayClient.fetchPayment(PAYMENT_ID))
                .thenReturn(providerPayment(PAYMENT_ID, ORDER_ID, "failed"));

        when(razorpayClient.fetchPaymentsForOrder(ORDER_ID))
                .thenReturn(new RazorpayClient.RazorpayOrderPaymentsResponse(
                        List.of(
                                providerPayment(PAYMENT_ID, ORDER_ID, "failed"),
                                providerPayment("pay_456", ORDER_ID, "created")
                        )
                ));

        webhookService.processWebhook(EVENT_ID, webhookBody("payment.failed"));

        verify(paymentService, never()).updatePaymentStatus(
                anyString(), any(PaymentStatus.class));
    }

    @Test
    void shouldMarkPaymentFailedWhenAllAttemptsFailed() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.failed"))
                .thenReturn(1);

        mockPaymentLookup();

        when(razorpayClient.fetchPayment(PAYMENT_ID))
                .thenReturn(providerPayment(PAYMENT_ID, ORDER_ID, "failed"));

        when(razorpayClient.fetchPaymentsForOrder(ORDER_ID))
                .thenReturn(new RazorpayClient.RazorpayOrderPaymentsResponse(
                        List.of(
                                providerPayment(PAYMENT_ID, ORDER_ID, "failed"),
                                providerPayment("pay_456", ORDER_ID, "failed")
                        )
                ));

        webhookService.processWebhook(EVENT_ID, webhookBody("payment.failed"));

        verify(paymentService).saveProviderPaymentId(
                PAYMENT_REFERENCE, ORDER_ID, PAYMENT_ID);

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.FAILED);
    }

    @Test
    void shouldMarkPaymentSuccessfulWhenAnotherAttemptWasCaptured() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.failed"))
                .thenReturn(1);

        mockPaymentLookup();

        when(razorpayClient.fetchPayment(PAYMENT_ID))
                .thenReturn(providerPayment(PAYMENT_ID, ORDER_ID, "failed"));

        when(razorpayClient.fetchPaymentsForOrder(ORDER_ID))
                .thenReturn(new RazorpayClient.RazorpayOrderPaymentsResponse(
                        List.of(
                                providerPayment(PAYMENT_ID, ORDER_ID, "failed"),
                                providerPayment("pay_456", ORDER_ID, "captured")
                        )
                ));

        webhookService.processWebhook(EVENT_ID, webhookBody("payment.failed"));

        verify(paymentService).saveProviderPaymentId(
                PAYMENT_REFERENCE, ORDER_ID, "pay_456");

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS);
    }

    @Test
    void shouldIgnoreDuplicateWebhookEvent() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.captured"))
                .thenReturn(0);

        webhookService.processWebhook(EVENT_ID, webhookBody("payment.captured"));

        verifyNoInteractions(paymentRepository, razorpayClient, paymentService);
    }

    @Test
    void shouldRejectInvalidWebhookEventId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> webhookService.processWebhook(" ", webhookBody("payment.captured"))
        );

        verifyNoInteractions(webhookEventRepository);
    }


    @Test
    void shouldRejectUnsupportedPaymentMethod() {

        when(webhookEventRepository.insertIfAbsent(EVENT_ID, "payment.captured"))
                .thenReturn(1);

        payment.setPaymentMethod(PaymentMethod.WALLET);

        when(paymentRepository.findWithOptimisticLockByProviderReference(ORDER_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalArgumentException.class,
                () -> webhookService.processWebhook(
                        EVENT_ID, webhookBody("payment.captured"))
        );

        verifyNoInteractions(razorpayClient, paymentService);
    }

}