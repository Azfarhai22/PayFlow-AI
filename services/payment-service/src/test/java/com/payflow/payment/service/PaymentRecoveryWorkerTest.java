package com.payflow.payment.service;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRecoveryWorkerTest {

    @Mock
    private PaymentService paymentService;

    @Mock
    private PaymentAdapterRegistry adapterRegistry;

    @Mock
    private PaymentAdapter walletAdapter;

    @InjectMocks
    private PaymentRecoveryWorker recoveryWorker;

    private Payment payment;

    @BeforeEach
    void setUp() {
        payment = new Payment();
        payment.setPaymentReference("PAY-TEST-001");
        payment.setUserId(101L);
        payment.setAmount(new BigDecimal("100.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setPaymentMethod(PaymentMethod.WALLET);

        lenient().when(adapterRegistry.getRequiredAdapter(PaymentMethod.WALLET))
                .thenReturn(walletAdapter);
    }

    @Test
    void shouldContinueProcessingNextPaymentWhenClaimedPaymentLookupFails() {
        String firstReference = "PAY-TEST-FAIL";
        String secondReference = "PAY-TEST-002";
        payment.setPaymentReference(secondReference);

        when(paymentService.findRecoveryCandidates())
                .thenReturn(List.of(firstReference, secondReference));
        when(paymentService.claimPaymentForRecovery(anyString(), anyString()))
                .thenReturn(true);
        when(paymentService.getClaimedPaymentForRecovery(eq(firstReference), anyString()))
                .thenThrow(new RuntimeException("Database lookup failed"));
        when(paymentService.getClaimedPaymentForRecovery(eq(secondReference), anyString()))
                .thenReturn(payment);

        stubSuccessfulInitiation(secondReference);

        recoveryWorker.recoverPayments();

        verify(walletAdapter).initiate(new PaymentInitiationRequest(
                101L, new BigDecimal("100.00"), "INR", secondReference
        ));

        verify(paymentService).completeRecovery(
                eq(secondReference), anyString(), eq(PaymentStatus.SUCCESS)
        );

        verify(paymentService, never()).completeRecovery(
                eq(firstReference), anyString(), any()
        );
    }

    @Test
    void shouldMarkPaymentSuccessfulWhenWalletDebitSucceeds() {
        prepareClaimedPayment();
        stubSuccessfulInitiation("PAY-TEST-001");

        recoveryWorker.recoverPayments();

        verify(walletAdapter).initiate(new PaymentInitiationRequest(
                101L, new BigDecimal("100.00"), "INR", "PAY-TEST-001"
        ));

        verify(paymentService).completeRecovery(
                eq("PAY-TEST-001"), anyString(), eq(PaymentStatus.SUCCESS)
        );
    }

    @Test
    void shouldMarkPaymentFailedWhenWalletRejectsDebit() {
        prepareClaimedPayment();

        doThrow(new WalletDebitRejectedException("Insufficient balance"))
                .when(walletAdapter)
                .initiate(any(PaymentInitiationRequest.class));

        recoveryWorker.recoverPayments();

        verify(paymentService).completeRecovery(
                eq("PAY-TEST-001"), anyString(), eq(PaymentStatus.FAILED)
        );

        verify(paymentService, never())
                .rescheduleRecovery(anyString(), anyString(), anyString());
    }

    @Test
    void shouldReschedulePaymentWhenWalletOutcomeIsUnknown() {
        prepareClaimedPayment();

        doThrow(new WalletOutcomeUnknownException("Wallet timeout"))
                .when(walletAdapter)
                .initiate(any(PaymentInitiationRequest.class));

        recoveryWorker.recoverPayments();

        verify(paymentService).rescheduleRecovery(
                eq("PAY-TEST-001"), anyString(), eq("Wallet timeout")
        );

        verify(paymentService, never())
                .completeRecovery(anyString(), anyString(), any());
    }

    @Test
    void shouldNotProcessPaymentWhenClaimFails() {
        when(paymentService.findRecoveryCandidates())
                .thenReturn(List.of("PAY-TEST-001"));
        when(paymentService.claimPaymentForRecovery(eq("PAY-TEST-001"), anyString()))
                .thenReturn(false);

        recoveryWorker.recoverPayments();

        verify(paymentService, never())
                .getClaimedPaymentForRecovery(anyString(), anyString());

        verifyNoInteractions(adapterRegistry, walletAdapter);
    }


    @Test
    void shouldVerifyAsyncProviderAndMarkPaymentSuccessful() {
        prepareClaimedPayment();
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setProviderReference("UPI-PROVIDER-REF-001");

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);
        when(walletAdapter.verifyStatus("UPI-PROVIDER-REF-001"))
                .thenReturn(PaymentProviderStatus.SUCCESS);

        recoveryWorker.recoverPayments();

        verify(walletAdapter).verifyStatus("UPI-PROVIDER-REF-001");
        verify(walletAdapter, never()).initiate(any(PaymentInitiationRequest.class));
        verify(paymentService).completeRecovery(
                eq("PAY-TEST-001"), anyString(), eq(PaymentStatus.SUCCESS)
        );
    }

    @Test
    void shouldVerifyAsyncProviderAndMarkPaymentFailed() {
        prepareClaimedPayment();
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setProviderReference("UPI-PROVIDER-REF-002");

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);
        when(walletAdapter.verifyStatus("UPI-PROVIDER-REF-002"))
                .thenReturn(PaymentProviderStatus.FAILED);

        recoveryWorker.recoverPayments();

        verify(walletAdapter).verifyStatus("UPI-PROVIDER-REF-002");
        verify(walletAdapter, never()).initiate(any(PaymentInitiationRequest.class));
        verify(paymentService).completeRecovery(
                eq("PAY-TEST-001"), anyString(), eq(PaymentStatus.FAILED)
        );
    }

    @Test
    void shouldRescheduleAsyncPaymentWhenProviderStatusIsPending() {
        prepareClaimedPayment();
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setProviderReference("UPI-PROVIDER-REF-003");

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);
        when(walletAdapter.verifyStatus("UPI-PROVIDER-REF-003"))
                .thenReturn(PaymentProviderStatus.PENDING);

        recoveryWorker.recoverPayments();

        verify(walletAdapter).verifyStatus("UPI-PROVIDER-REF-003");
        verify(walletAdapter, never()).initiate(any(PaymentInitiationRequest.class));
        verify(paymentService).rescheduleRecovery(
                eq("PAY-TEST-001"),
                anyString(),
                eq("Provider payment status is not final: PENDING")
        );
        verify(paymentService, never()).completeRecovery(
                anyString(), anyString(), any()
        );
    }

    @Test
    void shouldRescheduleAsyncPaymentWhenProviderReferenceIsMissing() {
        prepareClaimedPayment();
        payment.setPaymentMethod(PaymentMethod.UPI);

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenReturn(walletAdapter);

        recoveryWorker.recoverPayments();

        verify(walletAdapter, never()).verifyStatus(anyString());
        verify(walletAdapter, never()).initiate(any(PaymentInitiationRequest.class));
        verify(paymentService).rescheduleRecovery(
                eq("PAY-TEST-001"),
                anyString(),
                eq("Cannot verify asynchronous payment without provider reference")
        );
    }

    private void prepareClaimedPayment() {
        when(paymentService.findRecoveryCandidates())
                .thenReturn(List.of("PAY-TEST-001"));
        when(paymentService.claimPaymentForRecovery(eq("PAY-TEST-001"), anyString()))
                .thenReturn(true);
        when(paymentService.getClaimedPaymentForRecovery(eq("PAY-TEST-001"), anyString()))
                .thenReturn(payment);
    }

    private void stubSuccessfulInitiation(String paymentReference) {
        when(walletAdapter.initiate(any(PaymentInitiationRequest.class)))
                .thenReturn(new PaymentInitiationResult(
                        PaymentInitiationOutcome.COMPLETED,
                        paymentReference,
                        null
                ));
    }

    @Test
    void shouldHandleExceptionWhenFetchingRecoveryCandidatesFails() {
        when(paymentService.findRecoveryCandidates())
                .thenThrow(new RuntimeException("Database unavailable"));

        assertDoesNotThrow(() -> recoveryWorker.recoverPayments());

        verifyNoInteractions(adapterRegistry, walletAdapter);
    }

    @Test
    void shouldHandleNullRecoveryCandidatesSafely() {
        when(paymentService.findRecoveryCandidates()).thenReturn(null);

        assertDoesNotThrow(() -> recoveryWorker.recoverPayments());

        verifyNoInteractions(adapterRegistry, walletAdapter);

        verify(paymentService, never())
                .claimPaymentForRecovery(anyString(), anyString());
    }

    @Test
    void shouldContinueProcessingNextPaymentWhenClaimFails() {
        String firstReference = "PAY-TEST-FAIL";
        String secondReference = "PAY-TEST-002";
        payment.setPaymentReference(secondReference);

        when(paymentService.findRecoveryCandidates())
                .thenReturn(List.of(firstReference, secondReference));
        when(paymentService.claimPaymentForRecovery(eq(firstReference), anyString()))
                .thenThrow(new RuntimeException("Claim operation failed"));
        when(paymentService.claimPaymentForRecovery(eq(secondReference), anyString()))
                .thenReturn(true);
        when(paymentService.getClaimedPaymentForRecovery(eq(secondReference), anyString()))
                .thenReturn(payment);

        stubSuccessfulInitiation(secondReference);

        recoveryWorker.recoverPayments();

        verify(paymentService).getClaimedPaymentForRecovery(
                eq(secondReference), anyString()
        );

        verify(walletAdapter).initiate(new PaymentInitiationRequest(
                101L, new BigDecimal("100.00"), "INR", secondReference
        ));

        verify(paymentService, never()).getClaimedPaymentForRecovery(
                eq(firstReference), anyString()
        );
    }

    @Test
    void shouldRescheduleWhenPaymentMethodHasNoRecoveryAdapter() {
        prepareClaimedPayment();
        payment.setPaymentMethod(PaymentMethod.UPI);

        when(adapterRegistry.getRequiredAdapter(PaymentMethod.UPI))
                .thenThrow(new IllegalArgumentException(
                        "Payment method UPI is not enabled yet"
                ));

        recoveryWorker.recoverPayments();

        verify(paymentService).rescheduleRecovery(
                eq("PAY-TEST-001"),
                anyString(),
                eq("Payment method UPI is not enabled yet")
        );

        verify(paymentService, never()).completeRecovery(
                anyString(), anyString(), any()
        );
    }
}