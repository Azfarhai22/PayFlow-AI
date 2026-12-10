package com.payflow.wallet.controller;

import com.payflow.wallet.config.SecurityConfig;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.security.JwtService;
import com.payflow.wallet.security.ServiceJwtService;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalletController.class)
@Import(SecurityConfig.class)
class WalletControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WalletService walletService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private ServiceJwtService serviceJwtService;

    @Test
    void getTransactionHistory_validPagination_returnsOk() throws Exception {

        String token = "test-token";
        Long userId = 101L;

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        when(jwtService.isAccessToken(token)).thenReturn(true);
        when(jwtService.extractUserId(token)).thenReturn(userId);

        when(walletService.getTransactionHistory(
                eq(userId),
                any(Pageable.class)
        )).thenReturn(Page.empty(pageable));

        mockMvc.perform(
                get("/api/v1/wallets/{userId}/transactions", userId)
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + token)
        ).andExpect(status().isOk());
    }

    @Test
    void getTransactionHistory_negativePage_returnsBadRequest() throws Exception {

        when(jwtService.isAccessToken("test-token")).thenReturn(true);
        when(jwtService.extractUserId("test-token")).thenReturn(101L);

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "-1")
                        .param("size", "10")
                        .header("Authorization", "Bearer test-token")
        ).andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_zeroSize_returnsBadRequest() throws Exception {

        when(jwtService.isAccessToken("test-token")).thenReturn(true);
        when(jwtService.extractUserId("test-token")).thenReturn(101L);

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "0")
                        .param("size", "0")
                        .header("Authorization", "Bearer test-token")
        ).andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_sizeGreaterThan100_returnsBadRequest() throws Exception {

        when(jwtService.isAccessToken("test-token")).thenReturn(true);
        when(jwtService.extractUserId("test-token")).thenReturn(101L);

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "0")
                        .param("size", "101")
                        .header("Authorization", "Bearer test-token")
        ).andExpect(status().isBadRequest());
    }

    @Test
    void debitWallet_missingCurrency_returnsBadRequest() throws Exception {

        when(jwtService.isAccessToken("test-token")).thenReturn(true);
        when(jwtService.extractUserId("test-token")).thenReturn(101L);

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "PAY-TEST-001")
                        .header("Authorization", "Bearer test-token")
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(Long.class),
                any(BigDecimal.class),
                any(String.class)
        );
    }

    @Test
    void debitWallet_invalidCurrency_returnsBadRequest() throws Exception {

        when(jwtService.isAccessToken("test-token")).thenReturn(true);
        when(jwtService.extractUserId("test-token")).thenReturn(101L);

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "inr")
                        .header("Idempotency-Key", "PAY-TEST-002")
                        .header("Authorization", "Bearer test-token")
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(Long.class),
                any(BigDecimal.class),
                any(String.class)
        );
    }
}
