package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.repository.PaymentIdempotencyRepository;
import com.payflow.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({PaymentService.class, PaymentRequestHasher.class})
class PaymentIdempotencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17")
                    .withDatabaseName("payment_test_db")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentIdempotencyRepository idempotencyRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanDatabase() {
        paymentRepository.deleteAll();
        idempotencyRepository.deleteAll();
    }

    @Test
    void shouldCreateOnlyOnePaymentForSameRequestAndKey() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        Payment first = paymentService.createPayment(1L, request, "key-123");
        Payment second = paymentService.createPayment(1L, request, "key-123");

        assertEquals(first.getPaymentReference(), second.getPaymentReference());
        assertEquals(1, paymentRepository.count());
        assertEquals(1, idempotencyRepository.count());
    }

    @Test
    void shouldRejectDifferentRequestWithSameKey() {
        PaymentRequest firstRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "First payment"
        );

        PaymentRequest secondRequest = new PaymentRequest(
                new BigDecimal("700.00"),
                "INR",
                "Second payment"
        );

        paymentService.createPayment(1L, firstRequest, "key-123");

        assertThrows(
                IdempotencyConflictException.class,
                () -> paymentService.createPayment(1L, secondRequest, "key-123")
        );

        assertEquals(1, paymentRepository.count());
        assertEquals(1, idempotencyRepository.count());
    }

    @Test
    void shouldAllowSameKeyForDifferentUsers() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        Payment first = paymentService.createPayment(1L, request, "key-123");
        Payment second = paymentService.createPayment(2L, request, "key-123");

        assertNotEquals(first.getPaymentReference(), second.getPaymentReference());
        assertEquals(2, paymentRepository.count());
        assertEquals(2, idempotencyRepository.count());
    }

    @Test
    void shouldCreateOnlyOnePaymentForConcurrentDuplicateRequests() throws Exception {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Concurrent payment"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Payment> first = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start signal timed out");
                }
                return paymentService.createPayment(1L, request, "concurrent-key");
            });

            Future<Payment> second = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start signal timed out");
                }
                return paymentService.createPayment(1L, request, "concurrent-key");
            });

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            Payment firstPayment = first.get(30, TimeUnit.SECONDS);
            Payment secondPayment = second.get(30, TimeUnit.SECONDS);

            assertEquals(
                    firstPayment.getPaymentReference(),
                    secondPayment.getPaymentReference()
            );
        }

        assertEquals(1, paymentRepository.count());
        assertEquals(1, idempotencyRepository.count());
    }

    @Test
    void shouldRollbackIdempotencyRecordWhenPaymentCreationFails() {
        PaymentRequest invalidRequest = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "A".repeat(256)
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentService.createPayment(1L, invalidRequest, "rollback-key")
        );

        assertEquals(0, paymentRepository.count());
        assertEquals(0, idempotencyRepository.count());
    }

    @Test
    void shouldPersistPendingToProcessingTransition() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Status test"
        );

        Payment created = paymentService.createPayment(1L, request, "status-key-1");

        paymentService.updatePaymentStatus(
                created.getPaymentReference(),
                PaymentStatus.PROCESSING
        );

        Payment updated = paymentRepository
                .findByPaymentReference(created.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.PROCESSING, updated.getStatus());
    }

    @Test
    void shouldPersistProcessingToSuccessTransition() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Success test"
        );

        Payment created = paymentService.createPayment(1L, request, "status-key-2");

        paymentService.updatePaymentStatus(
                created.getPaymentReference(),
                PaymentStatus.PROCESSING
        );

        paymentService.updatePaymentStatus(
                created.getPaymentReference(),
                PaymentStatus.SUCCESS
        );

        Payment updated = paymentRepository
                .findByPaymentReference(created.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.SUCCESS, updated.getStatus());
    }

    @Test
    void shouldPersistProcessingToFailedTransition() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Failure test"
        );

        Payment created = paymentService.createPayment(1L, request, "status-key-3");

        paymentService.updatePaymentStatus(
                created.getPaymentReference(),
                PaymentStatus.PROCESSING
        );

        paymentService.updatePaymentStatus(
                created.getPaymentReference(),
                PaymentStatus.FAILED
        );

        Payment updated = paymentRepository
                .findByPaymentReference(created.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.FAILED, updated.getStatus());
    }

    @Test
    void shouldNotChangeDatabaseWhenStatusTransitionIsInvalid() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Invalid transition test"
        );

        Payment created = paymentService.createPayment(1L, request, "status-key-4");

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.updatePaymentStatus(
                        created.getPaymentReference(),
                        PaymentStatus.SUCCESS
                )
        );

        Payment unchanged = paymentRepository
                .findByPaymentReference(created.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.PENDING, unchanged.getStatus());
    }

    @Test
    void shouldThrowExceptionWhenUpdatingNonExistingPayment() {
        assertThrows(
                PaymentNotFoundException.class,
                () -> paymentService.updatePaymentStatus(
                        "PAY-DOES-NOT-EXIST",
                        PaymentStatus.PROCESSING
                )
        );
    }

    @Test
    void shouldPreventConcurrentPaymentStatusUpdates() throws Exception {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Concurrent status test"
        );

        Payment created = paymentService.createPayment(
                1L,
                request,
                "concurrent-status-key"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {

            Callable<String> updateTask = () -> {
                try {
                    transactionTemplate.execute(status -> {
                        Payment payment = paymentRepository
                                .findWithOptimisticLockByPaymentReference(
                                        created.getPaymentReference()
                                )
                                .orElseThrow();

                        ready.countDown();

                        try {
                            if (!start.await(10, TimeUnit.SECONDS)) {
                                throw new IllegalStateException(
                                        "Start signal timed out"
                                );
                            }
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(exception);
                        }

                        payment.transitionTo(PaymentStatus.PROCESSING);
                        paymentRepository.saveAndFlush(payment);

                        return null;
                    });

                    return "SUCCESS";

                } catch (OptimisticLockingFailureException exception) {
                    return "CONFLICT";
                }
            };

            Future<String> first = executor.submit(updateTask);
            Future<String> second = executor.submit(updateTask);

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            String firstResult = first.get(30, TimeUnit.SECONDS);
            String secondResult = second.get(30, TimeUnit.SECONDS);

            assertNotEquals(firstResult, secondResult);
            assertTrue(
                    firstResult.equals("SUCCESS") || secondResult.equals("SUCCESS")
            );
            assertTrue(
                    firstResult.equals("CONFLICT") || secondResult.equals("CONFLICT")
            );
        }

        Payment finalPayment = paymentRepository
                .findByPaymentReference(created.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.PROCESSING, finalPayment.getStatus());
    }


    @Test
    void shouldAllowOnlyOneWorkerToClaimPaymentConcurrently() throws Exception {
        Payment payment = createEligibleProcessingPayment("claim-concurrent");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> claimTask = () -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start signal timed out");
                }

                return paymentService.claimPaymentForRecovery(
                        payment.getPaymentReference(),
                        Thread.currentThread().getName()
                );
            };

            Future<Boolean> first = executor.submit(claimTask);
            Future<Boolean> second = executor.submit(claimTask);

            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            boolean firstResult = first.get(30, TimeUnit.SECONDS);
            boolean secondResult = second.get(30, TimeUnit.SECONDS);

            assertNotEquals(firstResult, secondResult);
        }

        Payment claimed = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertNotNull(claimed.getRecoveryLeaseOwner());
        assertNotNull(claimed.getRecoveryLeaseUntil());
    }

    @Test
    void shouldAllowAnotherWorkerToClaimAfterLeaseExpires() {
        Payment payment = createEligibleProcessingPayment("claim-expired");

        payment.setRecoveryLeaseOwner("old-worker");
        payment.setRecoveryLeaseUntil(LocalDateTime.now().minusSeconds(10));
        paymentRepository.saveAndFlush(payment);

        boolean claimed = paymentService.claimPaymentForRecovery(
                payment.getPaymentReference(),
                "new-worker"
        );

        assertTrue(claimed);

        Payment updated = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals("new-worker", updated.getRecoveryLeaseOwner());
    }

    @Test
    void shouldNotClaimPaymentRequiringReconciliation() {
        Payment payment = createEligibleProcessingPayment("claim-reconciliation");

        paymentService.updatePaymentStatus(
                payment.getPaymentReference(),
                PaymentStatus.REQUIRES_RECONCILIATION
        );

        boolean claimed = paymentService.claimPaymentForRecovery(
                payment.getPaymentReference(),
                "worker-1"
        );

        assertFalse(claimed);

        Payment updated = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals(
                PaymentStatus.REQUIRES_RECONCILIATION,
                updated.getStatus()
        );
        assertNull(updated.getRecoveryLeaseOwner());
    }

    @Test
    void shouldAllowOnlyUpiReconciliationPaymentToBeClaimedAgain() {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"), "INR", "UPI reconciliation test",
                com.payflow.payment.entity.PaymentMethod.UPI
        );
        Payment created = paymentService.createPayment(1L, request, "upi-reconciliation-claim");
        paymentService.updatePaymentStatus(created.getPaymentReference(), PaymentStatus.PROCESSING);
        paymentService.updatePaymentStatus(created.getPaymentReference(), PaymentStatus.REQUIRES_RECONCILIATION);

        Payment reconciling = paymentRepository.findByPaymentReference(created.getPaymentReference())
                .orElseThrow();
        reconciling.setNextRecoveryAt(LocalDateTime.now().minusSeconds(5));
        paymentRepository.saveAndFlush(reconciling);

        assertTrue(paymentService.claimPaymentForRecovery(created.getPaymentReference(), "upi-worker"));

        Payment claimed = paymentRepository.findByPaymentReference(created.getPaymentReference()).orElseThrow();
        assertEquals(PaymentStatus.REQUIRES_RECONCILIATION, claimed.getStatus());
        assertEquals("upi-worker", claimed.getRecoveryLeaseOwner());
    }

    private Payment createEligibleProcessingPayment(String idempotencyKey) {
        PaymentRequest request = new PaymentRequest(
                new BigDecimal("500.00"),
                "INR",
                "Recovery integration test"
        );

        Payment payment = paymentService.createPayment(
                1L,
                request,
                idempotencyKey
        );

        paymentService.updatePaymentStatus(
                payment.getPaymentReference(),
                PaymentStatus.PROCESSING
        );

        Payment processingPayment = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        processingPayment.setNextRecoveryAt(
                LocalDateTime.now().minusSeconds(10)
        );

        return paymentRepository.saveAndFlush(processingPayment);
    }

    @Test
    void shouldRecoverPaymentAfterPreviousWorkerLeaseExpires() {
        Payment payment = createEligibleProcessingPayment("crash-recovery");

        boolean firstClaim = paymentService.claimPaymentForRecovery(
                payment.getPaymentReference(),
                "worker-A"
        );

        assertTrue(firstClaim);

        Payment claimedByFirstWorker = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals("worker-A", claimedByFirstWorker.getRecoveryLeaseOwner());

        claimedByFirstWorker.setRecoveryLeaseUntil(
                LocalDateTime.now().minusSeconds(10)
        );

        paymentRepository.saveAndFlush(claimedByFirstWorker);

        boolean secondClaim = paymentService.claimPaymentForRecovery(
                payment.getPaymentReference(),
                "worker-B"
        );

        assertTrue(secondClaim);

        Payment recoveredPayment = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals("worker-B", recoveredPayment.getRecoveryLeaseOwner());
        assertEquals(PaymentStatus.PROCESSING, recoveredPayment.getStatus());
    }

    @Test
    void shouldRecoverPersistedPaymentAfterWorkerRestart() {
        Payment payment = createEligibleProcessingPayment("restart-recovery");

        assertTrue(
                paymentService.claimPaymentForRecovery(
                        payment.getPaymentReference(),
                        "worker-before-restart"
                )
        );

        Payment persistedPayment = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals(PaymentStatus.PROCESSING, persistedPayment.getStatus());

        persistedPayment.setRecoveryLeaseUntil(
                LocalDateTime.now().minusSeconds(10)
        );

        paymentRepository.saveAndFlush(persistedPayment);

        boolean recovered = paymentService.claimPaymentForRecovery(
                payment.getPaymentReference(),
                "worker-after-restart"
        );

        assertTrue(recovered);

        Payment recoveredPayment = paymentRepository
                .findByPaymentReference(payment.getPaymentReference())
                .orElseThrow();

        assertEquals("worker-after-restart", recoveredPayment.getRecoveryLeaseOwner());
        assertEquals(PaymentStatus.PROCESSING, recoveredPayment.getStatus());
    }
}
