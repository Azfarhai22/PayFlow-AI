package com.payflow.wallet.controller;

import com.payflow.wallet.config.SecurityConfig;
import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.security.JwtService;
import com.payflow.wallet.security.ServiceJwtService;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WalletController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "payflow.demo-funding.enabled=true")
class WalletControllerTest {

    private static final Long USER_ID = 101L;
    private static final String TOKEN = "test-token";
    private static final UUID PUBLIC_USER_ID =
            UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

    @Autowired private MockMvc mockMvc;
    @MockitoBean private WalletService walletService;
    @MockitoBean private IdempotencyService idempotencyService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private ServiceJwtService serviceJwtService;

    private void authenticate() {
        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(USER_ID);
        when(jwtService.extractPublicUserId(TOKEN)).thenReturn(PUBLIC_USER_ID);
    }

    private Wallet wallet() {
        return new Wallet(USER_ID, new BigDecimal("500.00"), "INR");
    }

    private void executeIdempotencyOperation(String key) {
        doAnswer(invocation -> {
            Supplier<?> operation = invocation.getArgument(3);
            return operation.get();
        }).when(idempotencyService).executeIdempotently(
                eq(USER_ID), eq(key), anyString(), any(Supplier.class),
                eq(WalletResponse.class));
    }

    @Test
    void getWallet_missingToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/me"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(walletService);
    }

    @Test
    void getWallet_returnsCurrentUsersWalletAndPublicUuid() throws Exception {
        authenticate();
        when(walletService.getWalletByUserId(USER_ID)).thenReturn(wallet());

        mockMvc.perform(get("/api/v1/wallets/me")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicUserId").value(PUBLIC_USER_ID.toString()))
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.currency").value("INR"));

        verify(walletService).getWalletByUserId(USER_ID);
    }

    @Test
    void createWallet_createsWalletForAuthenticatedUserWithoutRequestBody()
            throws Exception {
        authenticate();
        when(walletService.createWallet(USER_ID)).thenReturn(wallet());

        mockMvc.perform(post("/api/v1/wallets/me")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicUserId").value(PUBLIC_USER_ID.toString()))
                .andExpect(jsonPath("$.userId").doesNotExist());

        verify(walletService).createWallet(USER_ID);
    }

    @Test
    void createWallet_duplicateWallet_returnsConflict() throws Exception {
        authenticate();
        when(walletService.createWallet(USER_ID))
                .thenThrow(new DataIntegrityViolationException("Duplicate wallet"));

        mockMvc.perform(post("/api/v1/wallets/me")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isConflict());
    }

    @Test
    void creditWallet_usesAuthenticatedInternalIdAndIdempotency() throws Exception {
        authenticate();
        when(idempotencyService.generateRequestHash(
                "CREDIT", USER_ID, new BigDecimal("100.00"), "INR"))
                .thenReturn("credit-hash");
        when(walletService.creditWallet(USER_ID, new BigDecimal("100.00")))
                .thenReturn(wallet());
        executeIdempotencyOperation("CREDIT-TEST-001");

        mockMvc.perform(post("/api/v1/wallets/me/credit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "CREDIT-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicUserId").value(PUBLIC_USER_ID.toString()));

        verify(walletService).creditWallet(USER_ID, new BigDecimal("100.00"));
    }

    @Test
    void creditWallet_zeroAmount_returnsBadRequest() throws Exception {
        authenticate();
        mockMvc.perform(post("/api/v1/wallets/me/credit")
                        .param("amount", "0")
                        .header("Idempotency-Key", "CREDIT-TEST-002")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
        verify(walletService, never()).creditWallet(any(), any(BigDecimal.class));
    }

    @Test
    void creditWallet_missingIdempotencyKey_returnsBadRequest() throws Exception {
        authenticate();
        mockMvc.perform(post("/api/v1/wallets/me/credit")
                        .param("amount", "100.00")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fundDemoWallet_creditsAuthenticatedUsersWalletIdempotently() throws Exception {
        authenticate();
        when(idempotencyService.generateRequestHash(
                "DEMO_FUND", USER_ID, new BigDecimal("250.00"), "INR"))
                .thenReturn("demo-fund-hash");
        when(walletService.creditWallet(
                USER_ID, new BigDecimal("250.00"), "Sandbox demo funding"))
                .thenReturn(wallet());
        executeIdempotencyOperation("DEMO-FUND-TEST-001");

        mockMvc.perform(post("/api/v1/wallets/me/demo-funding")
                        .param("amount", "250.00")
                        .header("Idempotency-Key", "DEMO-FUND-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicUserId").value(PUBLIC_USER_ID.toString()));

        verify(walletService).creditWallet(
                USER_ID, new BigDecimal("250.00"), "Sandbox demo funding");
    }

    @Test
    void fundDemoWallet_amountAboveLimit_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(post("/api/v1/wallets/me/demo-funding")
                        .param("amount", "10000.01")
                        .header("Idempotency-Key", "DEMO-FUND-TEST-002")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(walletService);
    }

    @Test
    void debitWallet_validRequest_returnsOk() throws Exception {
        authenticate();
        when(idempotencyService.generateRequestHash(
                "DEBIT", USER_ID, new BigDecimal("100.00"), "INR"))
                .thenReturn("debit-hash");
        when(walletService.debitWallet(
                USER_ID, new BigDecimal("100.00"), "INR")).thenReturn(wallet());
        executeIdempotencyOperation("DEBIT-TEST-001");

        mockMvc.perform(post("/api/v1/wallets/me/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "DEBIT-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicUserId").value(PUBLIC_USER_ID.toString()));

        verify(walletService).debitWallet(USER_ID, new BigDecimal("100.00"), "INR");
    }

    @Test
    void debitWallet_invalidCurrency_returnsBadRequest() throws Exception {
        authenticate();
        mockMvc.perform(post("/api/v1/wallets/me/debit")
                        .param("amount", "100.00")
                        .param("currency", "inr")
                        .header("Idempotency-Key", "DEBIT-TEST-002")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
        verify(walletService, never()).debitWallet(any(), any(BigDecimal.class), anyString());
    }

    @Test
    void debitWallet_missingCurrency_returnsBadRequest() throws Exception {
        authenticate();
        mockMvc.perform(post("/api/v1/wallets/me/debit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "DEBIT-TEST-003")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_usesAuthenticatedUserAndReturnsPage()
            throws Exception {
        authenticate();
        when(walletService.getTransactionHistory(eq(USER_ID), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/wallets/me/transactions")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(walletService).getTransactionHistory(eq(USER_ID), any(Pageable.class));
    }

    @Test
    void getTransactionHistory_invalidPagination_returnsBadRequest()
            throws Exception {
        authenticate();
        mockMvc.perform(get("/api/v1/wallets/me/transactions")
                        .param("page", "-1")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest());
        verify(walletService, never()).getTransactionHistory(any(), any(Pageable.class));
    }

    @Test
    void numericUserIdRoute_isNoLongerExposed() throws Exception {
        authenticate();
        mockMvc.perform(get("/api/v1/wallets/101")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound());
    }
}