package com.payflow.payment.service;

import com.payflow.payment.client.WalletClient;
import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentOrchestratorTest {

    private static final Long USER_ID = 1L;
    private static final String PAYMENT_REFERENCE = "PAY-123";
    private static final String IDEMPOTENCY_KEY = "client-key-123";

    private final PaymentRequest request = new PaymentRequest(
            new BigDecimal("500.00"),
            "INR",
            "Test payment"
    );

    @Mock
    private PaymentService paymentService;

    @Mock
    private WalletClient walletClient;

    private PaymentOrchestrator paymentOrchestrator;

    @BeforeEach
    void setUp() {
        paymentOrchestrator = new PaymentOrchestrator(
                paymentService,
                walletClient
        );
    }

    @Test
    void shouldMarkPaymentSuccessfulWhenWalletDebitSucceeds() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(
                USER_ID, request, IDEMPOTENCY_KEY
        )).thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(
                PAYMENT_REFERENCE, USER_ID
        )).thenReturn(successfulPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID,
                request,
                IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.PROCESSING
        );

        verify(walletClient).debit(
                USER_ID,
                new BigDecimal("500.00"),
                "INR",
                PAYMENT_REFERENCE
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.SUCCESS
        );

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void shouldMarkPaymentFailedWhenWalletRejectsDebit() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment failedPayment = createPayment(PaymentStatus.FAILED);

        when(paymentService.createPayment(
                USER_ID, request, IDEMPOTENCY_KEY
        )).thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(
                PAYMENT_REFERENCE, USER_ID
        )).thenReturn(failedPayment);

        doThrow(new WalletDebitRejectedException("Insufficient balance"))
                .when(walletClient)
                .debit(
                        USER_ID,
                        new BigDecimal("500.00"),
                        "INR",
                        PAYMENT_REFERENCE
                );

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID,
                request,
                IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.FAILED
        );

        assertEquals(PaymentStatus.FAILED, result.getStatus());
    }

    @Test
    void shouldKeepPaymentProcessingWhenWalletOutcomeIsUnknown() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);

        when(paymentService.createPayment(
                USER_ID, request, IDEMPOTENCY_KEY
        )).thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(
                PAYMENT_REFERENCE, USER_ID
        )).thenReturn(processingPayment);

        doThrow(new WalletOutcomeUnknownException("Wallet timeout"))
                .when(walletClient)
                .debit(
                        USER_ID,
                        new BigDecimal("500.00"),
                        "INR",
                        PAYMENT_REFERENCE
                );

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID,
                request,
                IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.PROCESSING
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.SUCCESS
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.FAILED
        );

        assertEquals(PaymentStatus.PROCESSING, result.getStatus());
    }

    @Test
    void shouldNotDebitWalletAgainWhenPaymentIsAlreadySuccessful() {
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(
                USER_ID, request, IDEMPOTENCY_KEY
        )).thenReturn(successfulPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID,
                request,
                IDEMPOTENCY_KEY
        );

        verifyNoInteractions(walletClient);

        verify(paymentService, never()).updatePaymentStatus(
                anyString(),
                any(PaymentStatus.class)
        );

        assertSame(successfulPayment, result);
    }

    @Test
    void shouldRetryWalletDebitWithSamePaymentReferenceWhenProcessing() {
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(
                USER_ID, request, IDEMPOTENCY_KEY
        )).thenReturn(processingPayment);

        when(paymentService.getPaymentByReference(
                PAYMENT_REFERENCE, USER_ID
        )).thenReturn(successfulPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID,
                request,
                IDEMPOTENCY_KEY
        );

        verify(walletClient).debit(
                USER_ID,
                new BigDecimal("500.00"),
                "INR",
                PAYMENT_REFERENCE
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.PROCESSING
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE,
                PaymentStatus.SUCCESS
        );

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void shouldRejectUnenabledPaymentMethodWithoutCallingWallet() {
        PaymentRequest upiRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test UPI payment",
                PaymentMethod.UPI
        );

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> paymentOrchestrator.initiatePayment(
                        USER_ID,
                        upiRequest,
                        IDEMPOTENCY_KEY
                )
        );

        verifyNoInteractions(paymentService, walletClient);
    }

    private Payment createPayment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setPaymentReference(PAYMENT_REFERENCE);
        payment.setUserId(USER_ID);
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setDescription("Test payment");
        payment.setStatus(status);
        return payment;
    }
}