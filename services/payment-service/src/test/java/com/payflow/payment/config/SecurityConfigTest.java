package com.payflow.payment.config;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.client.RazorpaySignatureVerifier;
import com.payflow.payment.controller.PaymentController;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.security.JwtAuthenticationFilter;
import com.payflow.payment.security.JwtService;
import com.payflow.payment.service.PaymentOrchestrator;
import com.payflow.payment.service.PaymentService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private PaymentOrchestrator paymentOrchestrator;

    @MockitoBean
    private RazorpayClient razorpayClient;

    @MockitoBean
    private RazorpaySignatureVerifier razorpaySignatureVerifier;

    @MockitoBean
    private RazorpayProperties razorpayProperties;

    @Test
    void shouldRejectRequestWithoutJwt() throws Exception {
        mockMvc.perform(get("/api/v1/payments/test-reference"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(jwtService);
    }

    @Test
    void shouldRejectInvalidJwt() throws Exception {
        when(jwtService.isAccessToken("invalid-token"))
                .thenThrow(new JwtException("Invalid token"));

        mockMvc.perform(
                get("/api/v1/payments/test-reference")
                        .header("Authorization", "Bearer invalid-token")
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectRefreshToken() throws Exception {
        when(jwtService.isAccessToken("refresh-token"))
                .thenReturn(false);

        mockMvc.perform(
                get("/api/v1/payments/test-reference")
                        .header("Authorization", "Bearer refresh-token")
        ).andExpect(status().isUnauthorized());

        verify(jwtService, never()).extractUserId(anyString());
    }

    @Test
    void shouldAllowRequestWithValidAccessToken() throws Exception {
        when(jwtService.isAccessToken("access-token"))
                .thenReturn(true);

        when(jwtService.extractUserId("access-token"))
                .thenReturn(101L);
        when(jwtService.extractPublicUserId("access-token"))
                .thenReturn(UUID.fromString(
                        "550e8400-e29b-41d4-a716-446655440000"
                ));
        when(paymentService.getPaymentByReference("test-reference", 101L))
                .thenThrow(new PaymentNotFoundException("Payment not found"));

        mockMvc.perform(
                get("/api/v1/payments/test-reference")
                        .header("Authorization", "Bearer access-token")
        ).andExpect(status().isNotFound());

        verify(jwtService).isAccessToken("access-token");
        verify(jwtService).extractUserId("access-token");
        verify(jwtService).extractPublicUserId("access-token");
    }
}