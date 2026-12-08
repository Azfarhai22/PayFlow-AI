package com.payflow.payment.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    @Test
    void shouldReturn409WhenIdempotencyConflictOccurs() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        IdempotencyConflictException exception =
                new IdempotencyConflictException(
                        "Idempotency key already used with different request"
                );

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/payments");

        var response = handler.handleIdempotencyConflict(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "Idempotency key already used with different request",
                response.getBody().message()
        );
    }

    @Test
    void shouldReturn409WhenOptimisticLockConflictOccurs() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        OptimisticLockingFailureException exception =
                new OptimisticLockingFailureException("Concurrent update");

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/payments/PAY-123");

        var response = handler.handleOptimisticLockingFailure(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "Payment was modified by another transaction. Please retry.",
                response.getBody().message()
        );
    }

    @Test
    void shouldReturn409WhenPaymentStatusTransitionIsInvalid() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        IllegalStateException exception =
                new IllegalStateException("Invalid payment status transition");

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/payments/PAY-123");

        var response = handler.handleInvalidPaymentState(exception, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(
                "Invalid payment status transition",
                response.getBody().message()
        );
    }
}