
package com.payflow.payment.service;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private PaymentService paymentService;

    private Payment payment;

    @BeforeEach
    void setUp() {
        payment = new Payment();
        payment.setPaymentReference("PAY-123");
        payment.setUserId(1L);
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.PENDING);
    }

    @Test
    void shouldCreatePaymentSuccessfully() {
        when(paymentRepository.save(any(Payment.class))).thenReturn(payment);

        Payment result = paymentService.createPayment(
                1L, new BigDecimal("500.00"), "INR", "Test payment"
        );

        assertNotNull(result);
        assertEquals(PaymentStatus.PENDING, result.getStatus());
        assertEquals(new BigDecimal("500.00"), result.getAmount());
        verify(paymentRepository, times(1)).save(any(Payment.class));
    }

    @Test
    void shouldThrowExceptionForInvalidUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.createPayment(
                        0L, new BigDecimal("500.00"), "INR", "Test"
                ));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldThrowExceptionForInvalidAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.createPayment(
                        1L, BigDecimal.ZERO, "INR", "Test"
                ));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldThrowExceptionForInvalidCurrency() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.createPayment(
                        1L, new BigDecimal("500.00"), "IN", "Test"
                ));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldGetPaymentByReference() {
        when(paymentRepository.findByPaymentReference("PAY-123"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.getPaymentByReference("PAY-123");

        assertEquals("PAY-123", result.getPaymentReference());
    }

    @Test
    void shouldThrowExceptionWhenPaymentNotFound() {
        when(paymentRepository.findByPaymentReference("PAY-404"))
                .thenReturn(Optional.empty());

        assertThrows(PaymentNotFoundException.class,
                () -> paymentService.getPaymentByReference("PAY-404"));
    }

    @Test
    void shouldGetUserPaymentHistory() {
        when(paymentRepository.findByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(payment));

        List<Payment> result = paymentService.getUserPayments(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getUserId());
    }
}
