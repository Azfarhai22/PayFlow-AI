package com.payflow.payment.service;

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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RazorpayWebhookTransactionServiceTest {
    @Mock private RazorpayWebhookEventRepository eventRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentService paymentService;
    private RazorpayWebhookTransactionService service;
    private Payment payment;
    private static final String EVENT = "evt_123";
    private static final String ORDER = "order_123";
    private static final String PAY = "pay_123";

    @BeforeEach void setUp() {
        service = new RazorpayWebhookTransactionService(eventRepository, paymentRepository, paymentService);
        payment = new Payment();
        payment.setPaymentReference("PAY-123");
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setProviderReference(ORDER);
        payment.setStatus(PaymentStatus.PROCESSING);
    }

    private RazorpayClient.RazorpayPaymentResponse attempt(String id, String status) {
        return new RazorpayClient.RazorpayPaymentResponse(id, ORDER, status, 50000L, "INR");
    }
    private RazorpayClient.RazorpayOrderPaymentsResponse attempts(
            RazorpayClient.RazorpayPaymentResponse... values) {
        return new RazorpayClient.RazorpayOrderPaymentsResponse(values.length, List.of(values));
    }
    private void paymentExists() {
        when(paymentRepository.findWithOptimisticLockByProviderReference(ORDER))
                .thenReturn(Optional.of(payment));
    }

    @Test void duplicateEventDoesNotTouchPayment() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.captured")).thenReturn(0);
        service.processVerifiedWebhook(EVENT, "payment.captured", ORDER, PAY,
                attempt(PAY, "captured"), null);
        verifyNoInteractions(paymentRepository, paymentService);
    }

    @Test void capturedPaymentBecomesSuccessful() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.captured")).thenReturn(1);
        paymentExists();
        service.processVerifiedWebhook(EVENT, "payment.captured", ORDER, PAY,
                attempt(PAY, "captured"), null);
        verify(paymentService).saveProviderPaymentId("PAY-123", ORDER, PAY);
        verify(paymentService).updatePaymentStatus("PAY-123", PaymentStatus.SUCCESS);
    }

    @Test void capturedWebhookCanResolveReconciliationPayment() {
        payment.setStatus(PaymentStatus.REQUIRES_RECONCILIATION);
        when(eventRepository.insertIfAbsent(EVENT, "payment.captured")).thenReturn(1);
        paymentExists();

        service.processVerifiedWebhook(EVENT, "payment.captured", ORDER, PAY,
                attempt(PAY, "captured"), null);

        verify(paymentService).saveProviderPaymentId("PAY-123", ORDER, PAY);
        verify(paymentService).updatePaymentStatus("PAY-123", PaymentStatus.SUCCESS);
    }

    @Test void allFailedAttemptsMarkPaymentFailed() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.failed")).thenReturn(1);
        paymentExists();
        service.processVerifiedWebhook(EVENT, "payment.failed", ORDER, PAY,
                attempt(PAY, "failed"), attempts(
                        attempt(PAY, "failed"), attempt("pay_456", "failed")));
        verify(paymentService).updatePaymentStatus("PAY-123", PaymentStatus.FAILED);
    }

    @Test void pendingAttemptPreventsFailure() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.failed")).thenReturn(1);
        paymentExists();
        service.processVerifiedWebhook(EVENT, "payment.failed", ORDER, PAY,
                attempt(PAY, "failed"), attempts(
                        attempt(PAY, "failed"), attempt("pay_456", "created")));
        verifyNoInteractions(paymentService);
    }

    @Test void capturedAttemptWinsOverFailedAttempt() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.failed")).thenReturn(1);
        paymentExists();
        service.processVerifiedWebhook(EVENT, "payment.failed", ORDER, PAY,
                attempt(PAY, "failed"), attempts(
                        attempt(PAY, "failed"), attempt("pay_456", "captured")));
        verify(paymentService).saveProviderPaymentId("PAY-123", ORDER, "pay_456");
        verify(paymentService).updatePaymentStatus("PAY-123", PaymentStatus.SUCCESS);
    }

    @Test void incompleteAttemptCollectionDoesNotMarkPaymentFailed() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.failed")).thenReturn(1);
        paymentExists();
        var incomplete = new RazorpayClient.RazorpayOrderPaymentsResponse(
                2, List.of(attempt(PAY, "failed")));
        service.processVerifiedWebhook(EVENT, "payment.failed", ORDER, PAY,
                attempt(PAY, "failed"), incomplete);
        verifyNoInteractions(paymentService);
    }

    @Test void rejectsMismatchedProviderAmount() {
        when(eventRepository.insertIfAbsent(EVENT, "payment.captured")).thenReturn(1);
        paymentExists();
        var wrong = new RazorpayClient.RazorpayPaymentResponse(PAY, ORDER, "captured", 10000L, "INR");
        assertThrows(IllegalArgumentException.class, () ->
                service.processVerifiedWebhook(EVENT, "payment.captured", ORDER, PAY, wrong, null));
        verifyNoInteractions(paymentService);
    }
}
