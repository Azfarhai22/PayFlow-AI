package com.payflow.payment.controller;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.client.RazorpaySignatureVerifier;
import com.payflow.payment.config.RazorpayProperties;
import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.GlobalExceptionHandler;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.security.AuthenticatedUser;
import com.payflow.payment.security.JwtService;
import com.payflow.payment.service.PaymentOrchestrator;
import com.payflow.payment.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private PaymentOrchestrator paymentOrchestrator;

    @MockitoBean
    private RazorpayClient razorpayClient;

    @MockitoBean
    private RazorpaySignatureVerifier razorpaySignatureVerifier;

    @MockitoBean
    private RazorpayProperties razorpayProperties;

    private UsernamePasswordAuthenticationToken authenticatedUser() {
        return new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(1L, UUID.fromString("550e8400-e29b-41d4-a716-446655440000")),
                null,
                Collections.emptyList()
        );
    }

    @BeforeEach
    void setUp() {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authenticatedUser());
        SecurityContextHolder.setContext(context);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Payment createProcessingUpiPayment() {
        Payment payment = createPayment();
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setPaymentMethod(PaymentMethod.UPI);
        payment.setProviderReference("order_123");
        return payment;
    }

    @Test
    void shouldCreatePayment() throws Exception {
        when(paymentOrchestrator.initiatePayment(
                eq(1L),
                any(PaymentRequest.class),
                eq("key-123")
        )).thenReturn(createPayment());

        mockMvc.perform(post("/api/v1/payments")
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
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.userId").doesNotExist());

        verify(paymentOrchestrator).initiatePayment(
                eq(1L),
                any(PaymentRequest.class),
                eq("key-123")
        );
    }

    @Test
    void shouldGetPaymentByReference() throws Exception {
        when(paymentService.getPaymentByReference(
                eq("PAY-123"),
                eq(1L)
        )).thenReturn(createPayment());

        mockMvc.perform(get("/api/v1/payments/PAY-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.userId").doesNotExist());

        verify(paymentService).getPaymentByReference("PAY-123", 1L);
    }

    @Test
    void shouldReturnNotFoundWhenPaymentDoesNotExist() throws Exception {
        when(paymentService.getPaymentByReference(
                eq("PAY-999"),
                anyLong()
        )).thenThrow(new PaymentNotFoundException("Payment not found"));

        mockMvc.perform(get("/api/v1/payments/PAY-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Payment not found"))
                .andExpect(jsonPath("$.path").value("/api/v1/payments/PAY-999"));
    }

    @Test
    void shouldGetUserPaymentHistory() throws Exception {
        when(paymentService.getUserPayments(anyLong()))
                .thenReturn(List.of(createPayment()));

        mockMvc.perform(get("/api/v1/payments/user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$[0].amount").value(500.00))
                .andExpect(jsonPath("$[0].currency").value("INR"))
                .andExpect(jsonPath("$[0].userId").doesNotExist());

        verify(paymentService).getUserPayments(1L);
    }

    @Test
    void shouldRejectPaymentWithZeroAmount() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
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
    void shouldRejectPaymentWithMoreThanTwoDecimalPlaces() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "amount": 100.123,
                                    "currency": "INR",
                                    "description": "Test payment"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString(
                                "Amount can have maximum 2 decimal places"
                        )
                ));
    }

    @Test
    void shouldRejectPaymentWithoutAmount() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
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
        when(paymentOrchestrator.initiatePayment(
                eq(1L),
                any(PaymentRequest.class),
                eq("key-123")
        )).thenThrow(new IdempotencyConflictException(
                "Idempotency key already used with different request"
        ));

        mockMvc.perform(post("/api/v1/payments")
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
    void shouldVerifyAndCompleteRazorpayPayment() throws Exception {
        Payment payment = createProcessingUpiPayment();

        when(paymentService.getPaymentByReference("PAY-123", 1L))
                .thenReturn(payment);

        when(razorpaySignatureVerifier.verifySignature(
                "order_123", "pay_123", "valid_signature"
        )).thenReturn(true);

        when(razorpayClient.fetchPayment("pay_123"))
                .thenReturn(new RazorpayClient.RazorpayPaymentResponse(
                        "pay_123", "order_123", "captured", 50000L, "INR"
                ));

        when(paymentService.saveProviderPaymentId(
                "PAY-123", "order_123", "pay_123"
        )).thenReturn(payment);

        Payment successfulPayment = createProcessingUpiPayment();
        successfulPayment.setStatus(PaymentStatus.SUCCESS);

        when(paymentService.updatePaymentStatus(
                "PAY-123", PaymentStatus.SUCCESS
        )).thenReturn(successfulPayment);

        mockMvc.perform(post("/api/v1/payments/PAY-123/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "razorpayOrderId": "order_123",
                                "razorpayPaymentId": "pay_123",
                                "razorpaySignature": "valid_signature"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(paymentService).saveProviderPaymentId(
                "PAY-123", "order_123", "pay_123"
        );

        verify(paymentService).updatePaymentStatus(
                "PAY-123", PaymentStatus.SUCCESS
        );
    }

    @Test
    void shouldRejectInvalidRazorpaySignature() throws Exception {
        Payment payment = createProcessingUpiPayment();

        when(paymentService.getPaymentByReference("PAY-123", 1L))
                .thenReturn(payment);

        when(razorpaySignatureVerifier.verifySignature(
                "order_123", "pay_123", "invalid_signature"
        )).thenReturn(false);

        mockMvc.perform(post("/api/v1/payments/PAY-123/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "razorpayOrderId": "order_123",
                                "razorpayPaymentId": "pay_123",
                                "razorpaySignature": "invalid_signature"
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(razorpayClient);
        verify(paymentService, never()).saveProviderPaymentId(
                anyString(), anyString(), anyString()
        );
    }

    @Test
    void shouldRejectMismatchedRazorpayOrder() throws Exception {
        Payment payment = createProcessingUpiPayment();

        when(paymentService.getPaymentByReference("PAY-123", 1L))
                .thenReturn(payment);

        mockMvc.perform(post("/api/v1/payments/PAY-123/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "razorpayOrderId": "wrong_order",
                                "razorpayPaymentId": "pay_123",
                                "razorpaySignature": "valid_signature"
                            }
                            """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(razorpaySignatureVerifier, razorpayClient);
    }

    @Test
    void shouldRejectRazorpayPaymentWithWrongAmount() throws Exception {
        Payment payment = createProcessingUpiPayment();

        when(paymentService.getPaymentByReference("PAY-123", 1L))
                .thenReturn(payment);

        when(razorpaySignatureVerifier.verifySignature(
                "order_123", "pay_123", "valid_signature"
        )).thenReturn(true);

        when(razorpayClient.fetchPayment("pay_123"))
                .thenReturn(new RazorpayClient.RazorpayPaymentResponse(
                        "pay_123", "order_123", "captured", 10000L, "INR"
                ));

        mockMvc.perform(post("/api/v1/payments/PAY-123/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "razorpayOrderId": "order_123",
                                "razorpayPaymentId": "pay_123",
                                "razorpaySignature": "valid_signature"
                            }
                            """))
                .andExpect(status().isBadRequest());

        verify(paymentService, never()).saveProviderPaymentId(
                anyString(), anyString(), anyString()
        );
    }
}