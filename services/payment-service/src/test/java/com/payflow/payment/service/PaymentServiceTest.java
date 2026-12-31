
package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentIdempotency;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.repository.PaymentIdempotencyRepository;
import com.payflow.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentIdempotencyRepository idempotencyRepository;

    @Mock
    private PaymentRequestHasher requestHasher;

    @InjectMocks
    private PaymentService paymentService;

    private Payment payment;
    private PaymentRequest request;

    @BeforeEach
    void setUp() {
        payment = new Payment();
        payment.setPaymentReference("PAY-123");
        payment.setUserId(1L);
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.PENDING);

        request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test payment"
        );
    }

    @Test
    void shouldCreatePaymentSuccessfully() {
        when(requestHasher.hash(request)).thenReturn("hash-123");
        when(idempotencyRepository.insertIfAbsent(
                eq(1L), eq("key-123"), eq("hash-123"), any(String.class)
        )).thenReturn(1);
        when(paymentRepository.save(any(Payment.class))).thenReturn(payment);

        Payment result = paymentService.createPayment(1L, request, "key-123");

        assertNotNull(result);
        assertEquals(PaymentStatus.PENDING, result.getStatus());
        assertEquals(new BigDecimal("500.00"), result.getAmount());

        verify(idempotencyRepository).insertIfAbsent(
                eq(1L), eq("key-123"), eq("hash-123"), any(String.class)
        );
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void shouldReturnExistingPaymentForSameRequestAndKey() {
        when(requestHasher.hash(request)).thenReturn("hash-123");
        when(idempotencyRepository.insertIfAbsent(
                eq(1L), eq("key-123"), eq("hash-123"), any(String.class)
        )).thenReturn(0);

        PaymentIdempotency record = new PaymentIdempotency();
        record.setRequestHash("hash-123");
        record.setPaymentReference("PAY-123");

        when(idempotencyRepository.findByUserIdAndIdempotencyKey(1L, "key-123"))
                .thenReturn(Optional.of(record));
        when(paymentRepository.findByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.createPayment(1L, request, "key-123");

        assertEquals("PAY-123", result.getPaymentReference());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldThrowConflictForDifferentRequestWithSameKey() {
        when(requestHasher.hash(request)).thenReturn("new-hash");
        when(idempotencyRepository.insertIfAbsent(
                eq(1L), eq("key-123"), eq("new-hash"), any(String.class)
        )).thenReturn(0);

        PaymentIdempotency record = new PaymentIdempotency();
        record.setRequestHash("old-hash");
        record.setPaymentReference("PAY-123");

        when(idempotencyRepository.findByUserIdAndIdempotencyKey(1L, "key-123"))
                .thenReturn(Optional.of(record));

        assertThrows(
                IdempotencyConflictException.class,
                () -> paymentService.createPayment(1L, request, "key-123")
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldThrowExceptionForInvalidUserId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.createPayment(0L, request, "key-123")
        );

        verifyNoInteractions(paymentRepository, idempotencyRepository, requestHasher);
    }

    @Test
    void shouldThrowExceptionForInvalidAmount() {
        PaymentRequest invalidRequest = new PaymentRequest(
                BigDecimal.ZERO, "INR", "Test"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.createPayment(1L, invalidRequest, "key-123")
        );

        verifyNoInteractions(paymentRepository, idempotencyRepository, requestHasher);
    }

    @Test
    void shouldThrowExceptionForInvalidCurrency() {
        PaymentRequest invalidRequest = new PaymentRequest(
                new BigDecimal("500.00"), "IN", "Test"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.createPayment(1L, invalidRequest, "key-123")
        );

        verifyNoInteractions(paymentRepository, idempotencyRepository, requestHasher);
    }

    @Test
    void shouldThrowExceptionForInvalidIdempotencyKey() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.createPayment(1L, request, " ")
        );

        verifyNoInteractions(paymentRepository, idempotencyRepository, requestHasher);
    }

    @Test
    void shouldGetPaymentByReferenceForOwner() {
        when(paymentRepository.findByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.getPaymentByReference("PAY-123", 1L);

        assertEquals("PAY-123", result.getPaymentReference());
        assertEquals(1L, result.getUserId());
    }

    @Test
    void shouldThrowExceptionWhenPaymentNotFound() {
        when(paymentRepository.findByPaymentReference("PAY-404"))
                .thenReturn(Optional.empty());

        assertThrows(
                PaymentNotFoundException.class,
                () -> paymentService.getPaymentByReference("PAY-404", 1L)
        );
    }

    @Test
    void shouldGetUserPaymentHistory() {
        when(paymentRepository.findByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(payment));

        List<Payment> result = paymentService.getUserPayments(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getUserId());
    }


    @Test
    void shouldPersistProviderReferenceForProcessingPayment() {
        payment.setStatus(PaymentStatus.PROCESSING);

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.saveProviderReference(
                "PAY-123",
                "PROVIDER-REF-123"
        );

        assertEquals("PROVIDER-REF-123", result.getProviderReference());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldNotAllowChangingExistingProviderReference() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setProviderReference("PROVIDER-REF-OLD");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.saveProviderReference(
                        "PAY-123",
                        "PROVIDER-REF-NEW"
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectBlankProviderReference() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.saveProviderReference("PAY-123", " ")
        );

        verifyNoInteractions(paymentRepository);
    }


    @Test
    void shouldPersistProviderPaymentIdForMatchingOrder() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setProviderReference("order_123");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.saveProviderPaymentId(
                "PAY-123",
                "order_123",
                "pay_123"
        );

        assertEquals("pay_123", result.getProviderPaymentId());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldRejectProviderPaymentIdForMismatchedOrder() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setProviderReference("order_123");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.saveProviderPaymentId(
                        "PAY-123",
                        "order_456",
                        "pay_123"
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectProviderPaymentIdForNonProcessingPayment() {
        payment.setStatus(PaymentStatus.PENDING);
        payment.setProviderReference("order_123");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.saveProviderPaymentId(
                        "PAY-123",
                        "order_123",
                        "pay_123"
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldNotAllowChangingExistingProviderPaymentId() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setProviderReference("order_123");
        payment.setProviderPaymentId("pay_old");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.saveProviderPaymentId(
                        "PAY-123",
                        "order_123",
                        "pay_new"
                )
        );

        assertEquals("pay_old", payment.getProviderPaymentId());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectBlankProviderPaymentId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.saveProviderPaymentId(
                        "PAY-123",
                        "order_123",
                        " "
                )
        );

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldThrowExceptionWhenPaymentForProviderPaymentIdNotFound() {
        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-404"))
                .thenReturn(Optional.empty());

        assertThrows(
                PaymentNotFoundException.class,
                () -> paymentService.saveProviderPaymentId(
                        "PAY-404",
                        "order_123",
                        "pay_123"
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void shouldMovePaymentFromPendingToProcessing() {
        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.updatePaymentStatus(
                "PAY-123", PaymentStatus.PROCESSING
        );

        assertEquals(PaymentStatus.PROCESSING, result.getStatus());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldMovePaymentFromProcessingToSuccess() {
        payment.setStatus(PaymentStatus.PROCESSING);

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.updatePaymentStatus(
                "PAY-123", PaymentStatus.SUCCESS
        );

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void shouldMovePaymentFromProcessingToFailed() {
        payment.setStatus(PaymentStatus.PROCESSING);

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.updatePaymentStatus(
                "PAY-123", PaymentStatus.FAILED
        );

        assertEquals(PaymentStatus.FAILED, result.getStatus());
    }

    @Test
    void shouldRejectInvalidPaymentStatusTransition() {
        payment.setStatus(PaymentStatus.SUCCESS);

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.updatePaymentStatus(
                        "PAY-123", PaymentStatus.FAILED
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldThrowExceptionWhenPaymentStatusUpdateTargetNotFound() {
        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-404"))
                .thenReturn(Optional.empty());

        assertThrows(
                PaymentNotFoundException.class,
                () -> paymentService.updatePaymentStatus(
                        "PAY-404", PaymentStatus.PROCESSING
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldDenyPaymentAccessToAnotherUser() {
        when(paymentRepository.findByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                PaymentNotFoundException.class,
                () -> paymentService.getPaymentByReference("PAY-123", 2L)
        );
    }

    @Test
    void shouldRejectPaymentLookupWithInvalidUserId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.getPaymentByReference("PAY-123", 0L)
        );

        verifyNoInteractions(paymentRepository);
    }


    @Test
    void shouldScheduleRetryAfterFirstRecoveryAttempt() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryAttempts(0);
        payment.setRecoveryLeaseUntil(LocalDateTime.now().plusMinutes(1));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        paymentService.rescheduleRecovery(
                "PAY-123",
                "worker-1",
                "Wallet timeout"
        );

        assertEquals(1, payment.getRecoveryAttempts());
        assertEquals(PaymentStatus.PROCESSING, payment.getStatus());
        assertNotNull(payment.getNextRecoveryAt());
        assertEquals("Wallet timeout", payment.getLastRecoveryError());
        assertNull(payment.getRecoveryLeaseOwner());

        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldRequireReconciliationAfterSecondRecoveryAttempt() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryAttempts(1);
        payment.setRecoveryLeaseUntil(LocalDateTime.now().plusMinutes(1));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        paymentService.rescheduleRecovery(
                "PAY-123",
                "worker-1",
                "Wallet timeout"
        );

        assertEquals(2, payment.getRecoveryAttempts());
        assertEquals(
                PaymentStatus.REQUIRES_RECONCILIATION,
                payment.getStatus()
        );
        assertEquals("Wallet timeout", payment.getLastRecoveryError());
        assertNull(payment.getNextRecoveryAt());
        assertNull(payment.getRecoveryLeaseOwner());

        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldContinueSchedulingUpiRecoveryAfterSecondAttempt() {
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryAttempts(1);
        payment.setRecoveryLeaseUntil(LocalDateTime.now().plusMinutes(1));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        paymentService.rescheduleRecovery("PAY-123", "worker-1", "Provider status unknown");

        assertEquals(2, payment.getRecoveryAttempts());
        assertEquals(PaymentStatus.REQUIRES_RECONCILIATION, payment.getStatus());
        assertNotNull(payment.getNextRecoveryAt());
        assertNull(payment.getRecoveryLeaseOwner());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldRescheduleUpiReconciliationAfterFurtherUnknownAttempt() {
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setStatus(PaymentStatus.REQUIRES_RECONCILIATION);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryAttempts(2);
        payment.setRecoveryLeaseUntil(LocalDateTime.now().plusMinutes(1));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        paymentService.rescheduleRecovery("PAY-123", "worker-1", "Provider status unknown");

        assertEquals(3, payment.getRecoveryAttempts());
        assertEquals(PaymentStatus.REQUIRES_RECONCILIATION, payment.getStatus());
        assertNotNull(payment.getNextRecoveryAt());
        assertNull(payment.getRecoveryLeaseOwner());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldAllowProviderPaymentIdForReconcilingUpiPayment() {
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setStatus(PaymentStatus.REQUIRES_RECONCILIATION);
        payment.setProviderReference("order_123");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(payment)).thenReturn(payment);

        Payment result = paymentService.saveProviderPaymentId("PAY-123", "order_123", "pay_123");

        assertEquals("pay_123", result.getProviderPaymentId());
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldRejectRecoveryWhenWorkerDoesNotOwnLease() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-2");

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.rescheduleRecovery(
                        "PAY-123",
                        "worker-1",
                        "Wallet timeout"
                )
        );

        assertEquals(0, payment.getRecoveryAttempts());
        verify(paymentRepository, never()).save(any(Payment.class));
    }


    @Test
    void shouldRejectClaimedPaymentWhenLeaseHasExpired() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryLeaseUntil(LocalDateTime.now().minusSeconds(10));

        when(paymentRepository.findByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.getClaimedPaymentForRecovery(
                        "PAY-123",
                        "worker-1"
                )
        );
    }

    @Test
    void shouldRejectRecoveryCompletionWhenLeaseHasExpired() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryLeaseUntil(LocalDateTime.now().minusSeconds(10));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.completeRecovery(
                        "PAY-123",
                        "worker-1",
                        PaymentStatus.SUCCESS
                )
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectRecoveryRescheduleWhenLeaseHasExpired() {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setRecoveryLeaseOwner("worker-1");
        payment.setRecoveryLeaseUntil(LocalDateTime.now().minusSeconds(10));

        when(paymentRepository.findWithOptimisticLockByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.rescheduleRecovery(
                        "PAY-123",
                        "worker-1",
                        "Wallet timeout"
                )
        );

        assertEquals(0, payment.getRecoveryAttempts());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRejectPaymentHistoryWithInvalidUserId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.getUserPayments(0L)
        );

        verifyNoInteractions(paymentRepository);
    }

}