package com.payflow.payment.controller;

import com.payflow.payment.client.RazorpayWebhookSignatureVerifier;
import com.payflow.payment.security.JwtService;
import com.payflow.payment.service.RazorpayWebhookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RazorpayWebhookController.class)
@AutoConfigureMockMvc(addFilters = false)
class RazorpayWebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RazorpayWebhookSignatureVerifier signatureVerifier;

    @MockitoBean
    private RazorpayWebhookService webhookService;

    @MockitoBean
    private JwtService jwtService;

    private static final String WEBHOOK_URL =
            "/api/v1/payments/webhook/razorpay";

    private static final String RAW_BODY =
            "{\"event\":\"payment.captured\"}";

    @Test
    void validSignature_shouldProcessWebhookAndReturn200()
            throws Exception {

        when(signatureVerifier.verifySignature(
                RAW_BODY, "valid-signature"
        )).thenReturn(true);

        mockMvc.perform(post(WEBHOOK_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", "valid-signature")
                        .header("x-razorpay-event-id", "event_123")
                        .content(RAW_BODY))
                .andExpect(status().isOk());

        verify(webhookService).processWebhook("event_123", RAW_BODY);
    }

    @Test
    void invalidSignature_shouldReturn400AndNotProcessWebhook()
            throws Exception {

        when(signatureVerifier.verifySignature(
                RAW_BODY, "invalid-signature"
        )).thenReturn(false);

        mockMvc.perform(post(WEBHOOK_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", "invalid-signature")
                        .header("x-razorpay-event-id", "event_123")
                        .content(RAW_BODY))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(webhookService);
    }

    @Test
    void missingSignatureHeader_shouldReturn400()
            throws Exception {

        mockMvc.perform(post(WEBHOOK_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-razorpay-event-id", "event_123")
                        .content(RAW_BODY))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(webhookService);
    }

    @Test
    void missingEventIdHeader_shouldReturn400()
            throws Exception {

        mockMvc.perform(post(WEBHOOK_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Razorpay-Signature", "valid-signature")
                        .content(RAW_BODY))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(webhookService);
    }
}