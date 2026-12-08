
package com.payflow.payment.controller;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @Test
    void shouldCreatePayment() throws Exception {
        when(paymentService.createPayment(
                1L, new BigDecimal("500.00"), "INR", "Test payment"
        )).thenReturn(createPayment());

        mockMvc.perform(post("/api/v1/payments")
                        .param("userId", "1")
                        .param("amount", "500.00")
                        .param("currency", "INR")
                        .param("description", "Test payment"))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentReference").value("PAY-123"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void shouldGetPaymentByReference() throws Exception {
        when(paymentService.getPaymentByReference("PAY-123"))
                .thenReturn(createPayment());

        mockMvc.perform(get("/api/v1/payments/PAY-123"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentReference").value("PAY-123"));
    }

    @Test
    void shouldGetUserPaymentHistory() throws Exception {
        when(paymentService.getUserPayments(1L))
                .thenReturn(List.of(createPayment()));

        mockMvc.perform(get("/api/v1/payments/user/1"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(1));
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
}

