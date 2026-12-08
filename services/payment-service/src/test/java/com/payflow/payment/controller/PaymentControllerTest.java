
package com.payflow.payment.controller;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.security.JwtService;
import com.payflow.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void shouldCreatePayment() throws Exception {
        when(paymentService.createPayment(
                1L,
                new PaymentRequest(
                        new BigDecimal("500.00"),
                        "INR",
                        "Test payment"
                ),
                "key-123"
        )).thenReturn(createPayment());

        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "amount": 500.00,
                                    "currency": "INR",
                                    "description": "Test payment"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void shouldGetPaymentByReference() throws Exception {
        when(paymentService.getPaymentByReference("PAY-123"))
                .thenReturn(createPayment());

        mockMvc.perform(get("/api/v1/payments/PAY-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.userId").doesNotExist());
    }


    @Test
    void shouldReturnNotFoundWhenPaymentDoesNotExist() throws Exception {
        when(paymentService.getPaymentByReference("PAY-999"))
                .thenThrow(new PaymentNotFoundException("Payment not found"));

        mockMvc.perform(get("/api/v1/payments/PAY-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Payment not found"))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/PAY-999"));
    }


    @Test
    void shouldGetUserPaymentHistory() throws Exception {
        when(paymentService.getUserPayments(1L))
                .thenReturn(List.of(createPayment()));

        mockMvc.perform(get("/api/v1/payments/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$[0].amount").value(500.00))
                .andExpect(jsonPath("$[0].userId").doesNotExist());
    }

    private Payment createPayment() {
        Payment payment = new Payment();
        payment.setPaymentReference("PAY-123");
        payment.setUserId(1L);
        payment.setAmount(new BigDecimal("500.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.PENDING);
        payment.setDescription("Test payment");
        return payment;
    }


    @Test
    void shouldRejectPaymentWithZeroAmount() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 0,
                                "currency": "INR",
                                "description": "Test payment"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("Amount must be greater than zero")
                ))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"));
    }

    @Test
    void shouldRejectPaymentWithInvalidCurrency() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 500,
                                "currency": "IN",
                                "description": "Test payment"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("Currency must be a valid")
                ));
    }

    @Test
    void shouldRejectPaymentWithoutAmount() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "currency": "INR",
                                "description": "Test payment"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("Amount is required")
                ));
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 500,
                                "currency":
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid or missing request body"))
                .andExpect(jsonPath("$.path").value("/api/v1/payments"));
    }

    @Test
    void shouldReturnConflictWhenIdempotencyKeyIsReused() throws Exception {
        when(paymentService.createPayment(
                1L,
                new PaymentRequest(
                        new BigDecimal("500.00"),
                        "INR",
                        "Test payment"
                ),
                "key-123"
        )).thenThrow(new IdempotencyConflictException(
                "Idempotency key already used with different request"
        ));

        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 500.00,
                                "currency": "INR",
                                "description": "Test payment"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Idempotency key already used with different request"
                ));
    }

    @Test
    void shouldRejectPaymentWithoutIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 500.00,
                                "currency": "INR",
                                "description": "Test payment"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Required request header is missing: Idempotency-Key"
                ));
    }

}
