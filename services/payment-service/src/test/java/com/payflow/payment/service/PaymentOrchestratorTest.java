package com.payflow.payment.service;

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

import static org.junit.jupiter.api.Assertions.*;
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
    private PaymentAdapterRegistry adapterRegistry;

    @Mock
    private PaymentAdapter walletAdapter;

    private PaymentOrchestrator paymentOrchestrator;

    @BeforeEach
    void setUp() {
        paymentOrchestrator = new PaymentOrchestrator(
                paymentService,
                adapterRegistry
        );

        lenient().when(adapterRegistry.getRequiredAdapter(PaymentMethod.WALLET))
                .thenReturn(walletAdapter);
    }

    @Test
    void shouldMarkPaymentSuccessfulWhenWalletDebitSucceeds() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(USER_ID, request, IDEMPOTENCY_KEY))
                .thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(successfulPayment);

        when(walletAdapter.initiate(any(PaymentInitiationRequest.class)))
                .thenReturn(new PaymentInitiationResult(
                        PaymentInitiationOutcome.COMPLETED,
                        PAYMENT_REFERENCE,
                        null
                ));

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, request, IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.PROCESSING
        );

        verify(walletAdapter).initiate(
                new PaymentInitiationRequest(
                        USER_ID,
                        new BigDecimal("500.00"),
                        "INR",
                        PAYMENT_REFERENCE
                )
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS
        );

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void shouldMarkPaymentFailedWhenWalletRejectsDebit() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment failedPayment = createPayment(PaymentStatus.FAILED);

        when(paymentService.createPayment(USER_ID, request, IDEMPOTENCY_KEY))
                .thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(failedPayment);

        doThrow(new WalletDebitRejectedException("Insufficient balance"))
                .when(walletAdapter)
                .initiate(any(PaymentInitiationRequest.class));

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, request, IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.FAILED
        );

        assertEquals(PaymentStatus.FAILED, result.getStatus());
    }

    @Test
    void shouldKeepPaymentProcessingWhenWalletOutcomeIsUnknown() {
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);

        when(paymentService.createPayment(USER_ID, request, IDEMPOTENCY_KEY))
                .thenReturn(pendingPayment);

        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(processingPayment);

        doThrow(new WalletOutcomeUnknownException("Wallet timeout"))
                .when(walletAdapter)
                .initiate(any(PaymentInitiationRequest.class));

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, request, IDEMPOTENCY_KEY
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.PROCESSING
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.FAILED
        );

        assertEquals(PaymentStatus.PROCESSING, result.getStatus());
    }

    @Test
    void shouldNotDebitWalletAgainWhenPaymentIsAlreadySuccessful() {
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(USER_ID, request, IDEMPOTENCY_KEY))
                .thenReturn(successfulPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, request, IDEMPOTENCY_KEY
        );

        verifyNoInteractions(walletAdapter);

        verify(paymentService, never()).updatePaymentStatus(
                anyString(), any(PaymentStatus.class)
        );

        assertSame(successfulPayment, result);
    }

    @Test
    void shouldRetryWalletDebitWithSamePaymentReferenceWhenProcessing() {
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);
        Payment successfulPayment = createPayment(PaymentStatus.SUCCESS);

        when(paymentService.createPayment(USER_ID, request, IDEMPOTENCY_KEY))
                .thenReturn(processingPayment);

        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(successfulPayment);

        when(walletAdapter.initiate(any(PaymentInitiationRequest.class)))
                .thenReturn(new PaymentInitiationResult(
                        PaymentInitiationOutcome.COMPLETED,
                        PAYMENT_REFERENCE,
                        null
                ));

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, request, IDEMPOTENCY_KEY
        );

        verify(walletAdapter).initiate(
                new PaymentInitiationRequest(
                        USER_ID,
                        new BigDecimal("500.00"),
                        "INR",
                        PAYMENT_REFERENCE
                )
        );

        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.PROCESSING
        );

        verify(paymentService).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS
        );

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void shouldRejectUnenabledPaymentMethodWithoutCreatingPayment() {
        PaymentRequest upiRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test UPI payment",
                PaymentMethod.UPI
        );

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenThrow(new IllegalArgumentException(
                        "Payment method UPI is not enabled yet"
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> paymentOrchestrator.initiatePayment(
                        USER_ID, upiRequest, IDEMPOTENCY_KEY
                )
        );

        verifyNoInteractions(paymentService);
    }


    @Test
    void shouldPersistProviderReferenceForAsyncPaymentInitiation() {
        PaymentRequest upiRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test UPI payment",
                PaymentMethod.UPI
        );
        Payment pendingPayment = createPayment(PaymentStatus.PENDING);
        pendingPayment.setPaymentMethod(PaymentMethod.UPI);
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);
        processingPayment.setPaymentMethod(PaymentMethod.UPI);

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);
        when(paymentService.createPayment(USER_ID, upiRequest, IDEMPOTENCY_KEY))
                .thenReturn(pendingPayment);
        when(walletAdapter.initiate(any(PaymentInitiationRequest.class)))
                .thenReturn(new PaymentInitiationResult(
                        PaymentInitiationOutcome.CUSTOMER_ACTION_REQUIRED,
                        "UPI-PROVIDER-REF-123",
                        "https://checkout.example.test/session"
                ));
        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(processingPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, upiRequest, IDEMPOTENCY_KEY
        );

        verify(paymentService).saveProviderReference(
                PAYMENT_REFERENCE,
                "UPI-PROVIDER-REF-123"
        );
        verify(paymentService, never()).updatePaymentStatus(
                PAYMENT_REFERENCE, PaymentStatus.SUCCESS
        );
        assertEquals(PaymentStatus.PROCESSING, result.getStatus());
    }

    @Test
    void shouldNotReinitiateExistingProcessingAsyncPayment() {
        PaymentRequest upiRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test UPI payment",
                PaymentMethod.UPI
        );
        Payment processingPayment = createPayment(PaymentStatus.PROCESSING);
        processingPayment.setPaymentMethod(PaymentMethod.UPI);

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);
        when(paymentService.createPayment(USER_ID, upiRequest, IDEMPOTENCY_KEY))
                .thenReturn(processingPayment);
        when(paymentService.getPaymentByReference(PAYMENT_REFERENCE, USER_ID))
                .thenReturn(processingPayment);

        Payment result = paymentOrchestrator.initiatePayment(
                USER_ID, upiRequest, IDEMPOTENCY_KEY
        );

        verify(walletAdapter, never()).initiate(any(PaymentInitiationRequest.class));
        verify(paymentService, never()).saveProviderReference(anyString(), anyString());
        verify(paymentService, never()).updatePaymentStatus(
                anyString(), any(PaymentStatus.class)
        );
        assertEquals(PaymentStatus.PROCESSING, result.getStatus());
    }

    private Payment createPayment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setPaymentReference(PAYMENT_REFERENCE);
        payment.setUserId(USER_ID);
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setDescription("Test payment");
        payment.setStatus(status);
        payment.setPaymentMethod(PaymentMethod.WALLET);
        return payment;
    }
}