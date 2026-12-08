package com.payflow.payment.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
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
}