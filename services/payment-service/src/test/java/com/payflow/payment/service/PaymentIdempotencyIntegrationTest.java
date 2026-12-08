package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.repository.PaymentIdempotencyRepository;
import com.payflow.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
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
}
