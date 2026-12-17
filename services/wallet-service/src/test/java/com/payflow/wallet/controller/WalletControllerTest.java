package com.payflow.wallet.controller;

import com.payflow.wallet.config.SecurityConfig;
import com.payflow.wallet.dto.WalletResponse;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.security.JwtService;
import java.util.UUID;
import com.payflow.wallet.security.ServiceJwtService;
import com.payflow.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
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

    private static final Long USER_ID = 101L;
    private static final String TOKEN = "test-token";

    private void authenticate() {
        when(jwtService.isAccessToken(TOKEN)).thenReturn(true);
        when(jwtService.extractUserId(TOKEN)).thenReturn(USER_ID);
        when(jwtService.extractPublicUserId(TOKEN)).thenReturn(UUID.fromString("550e8400-e29b-41d4-a716-446655440000"));
    }

    private Wallet createWallet() {
        return new Wallet(
                USER_ID,
                new BigDecimal("500.00"),
                "INR"
        );
    }

    private void executeIdempotencyOperation(String key) {
        doAnswer(invocation -> {
            Supplier<?> operation = invocation.getArgument(3);
            return operation.get();
        }).when(idempotencyService).executeIdempotently(
                eq(USER_ID),
                eq(key),
                anyString(),
                any(Supplier.class),
                eq(WalletResponse.class)
        );
    }

    // ---------------- AUTHENTICATION ----------------

    @Test
    void getWallet_missingToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(
                get("/api/v1/wallets/101")
        ).andExpect(status().isUnauthorized());

        verify(walletService, never()).getWalletByUserId(any());
    }

    @Test
    void getWallet_invalidToken_returnsUnauthorized() throws Exception {
        when(jwtService.isAccessToken(TOKEN)).thenReturn(false);

        mockMvc.perform(
                get("/api/v1/wallets/101")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isUnauthorized());

        verify(walletService, never()).getWalletByUserId(any());
    }

    // ---------------- CREATE WALLET ----------------

    @Test
    void createWallet_validRequest_returnsOk() throws Exception {
        authenticate();

        when(walletService.createWallet(USER_ID))
                .thenReturn(createWallet());

        mockMvc.perform(
                        post("/api/v1/wallets")
                                .contentType(APPLICATION_JSON)
                                .content("""
                                {
                                  "userId": 101
                                }
                                """)
                                .header("Authorization", "Bearer " + TOKEN)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(101))
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.currency").value("INR"));

        verify(walletService).createWallet(USER_ID);
    }

    @Test
    void createWallet_differentUserId_returnsForbidden() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 202
                                }
                                """)
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isForbidden());

        verify(walletService, never()).createWallet(any());
    }

    @Test
    void createWallet_missingUserId_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets")
                        .contentType(APPLICATION_JSON)
                        .content("{}")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).createWallet(any());
    }

    @Test
    void createWallet_duplicateWallet_returnsConflict() throws Exception {
        authenticate();

        when(walletService.createWallet(USER_ID))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate wallet"
                ));

        mockMvc.perform(
                post("/api/v1/wallets")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 101
                                }
                                """)
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isConflict());
    }

    // ---------------- GET WALLET ----------------

    @Test
    void getWallet_validUser_returnsOk() throws Exception {
        authenticate();

        when(walletService.getWalletByUserId(USER_ID))
                .thenReturn(createWallet());

        mockMvc.perform(
                        get("/api/v1/wallets/101")
                                .header("Authorization", "Bearer " + TOKEN)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(101))
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.currency").value("INR"));

        verify(walletService).getWalletByUserId(USER_ID);
    }

    @Test
    void getWallet_differentUserId_returnsForbidden() throws Exception {
        authenticate();

        mockMvc.perform(
                get("/api/v1/wallets/202")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isForbidden());

        verify(walletService, never()).getWalletByUserId(any());
    }

    // ---------------- CREDIT WALLET ----------------

    @Test
    void creditWallet_validRequest_returnsOk() throws Exception {
        authenticate();

        when(idempotencyService.generateRequestHash(
                "CREDIT",
                USER_ID,
                new BigDecimal("100.00"),
                "INR"
        )).thenReturn("credit-hash");

        when(walletService.creditWallet(
                USER_ID,
                new BigDecimal("100.00")
        )).thenReturn(createWallet());

        executeIdempotencyOperation("CREDIT-TEST-001");

        mockMvc.perform(
                post("/api/v1/wallets/101/credit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "CREDIT-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isOk());

        verify(walletService).creditWallet(
                USER_ID,
                new BigDecimal("100.00")
        );
    }

    @Test
    void creditWallet_zeroAmount_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/credit")
                        .param("amount", "0")
                        .header("Idempotency-Key", "CREDIT-TEST-002")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).creditWallet(
                any(),
                any(BigDecimal.class)
        );
    }

    @Test
    void creditWallet_moreThanTwoDecimalPlaces_returnsBadRequest()
            throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/credit")
                        .param("amount", "100.123")
                        .header("Idempotency-Key", "CREDIT-TEST-003")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).creditWallet(
                any(),
                any(BigDecimal.class)
        );
    }

    @Test
    void creditWallet_missingIdempotencyKey_returnsBadRequest()
            throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/credit")
                        .param("amount", "100.00")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).creditWallet(
                any(),
                any(BigDecimal.class)
        );
    }

    @Test
    void creditWallet_blankIdempotencyKey_returnsBadRequest()
            throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/credit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", " ")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).creditWallet(
                any(),
                any(BigDecimal.class)
        );
    }

    @Test
    void creditWallet_differentUserId_returnsForbidden() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/202/credit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "CREDIT-TEST-004")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isForbidden());

        verify(walletService, never()).creditWallet(
                any(),
                any(BigDecimal.class)
        );
    }

    // ---------------- DEBIT WALLET ----------------

    @Test
    void debitWallet_validRequest_returnsOk() throws Exception {
        authenticate();

        when(idempotencyService.generateRequestHash(
                "DEBIT",
                USER_ID,
                new BigDecimal("100.00"),
                "INR"
        )).thenReturn("debit-hash");

        when(walletService.debitWallet(
                USER_ID,
                new BigDecimal("100.00"),
                "INR"
        )).thenReturn(createWallet());

        executeIdempotencyOperation("DEBIT-TEST-001");

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "DEBIT-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isOk());

        verify(walletService).debitWallet(
                USER_ID,
                new BigDecimal("100.00"),
                "INR"
        );
    }

    @Test
    void debitWallet_missingCurrency_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .header("Idempotency-Key", "PAY-TEST-001")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void debitWallet_invalidCurrency_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "inr")
                        .header("Idempotency-Key", "PAY-TEST-002")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void debitWallet_zeroAmount_returnsBadRequest() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "0")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "PAY-TEST-003")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void debitWallet_missingIdempotencyKey_returnsBadRequest()
            throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());

        verify(walletService, never()).debitWallet(
                any(),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void debitWallet_differentUserId_returnsForbidden() throws Exception {
        authenticate();

        mockMvc.perform(
                post("/api/v1/wallets/202/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "PAY-TEST-004")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isForbidden());

        verify(walletService, never()).debitWallet(
                any(),
                any(BigDecimal.class),
                anyString()
        );
    }

    // ---------------- TRANSACTION HISTORY ----------------

    @Test
    void getTransactionHistory_validPagination_returnsOk()
            throws Exception {

        authenticate();

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        when(walletService.getTransactionHistory(
                eq(USER_ID),
                any(Pageable.class)
        )).thenReturn(Page.empty(pageable));

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isOk());
    }

    @Test
    void getTransactionHistory_negativePage_returnsBadRequest()
            throws Exception {

        authenticate();

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "-1")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_zeroSize_returnsBadRequest()
            throws Exception {

        authenticate();

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "0")
                        .param("size", "0")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_sizeGreaterThan100_returnsBadRequest()
            throws Exception {

        authenticate();

        mockMvc.perform(
                get("/api/v1/wallets/101/transactions")
                        .param("page", "0")
                        .param("size", "101")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void getTransactionHistory_differentUserId_returnsForbidden()
            throws Exception {

        authenticate();

        mockMvc.perform(
                get("/api/v1/wallets/202/transactions")
                        .header("Authorization", "Bearer " + TOKEN)
        ).andExpect(status().isForbidden());

        verify(walletService, never()).getTransactionHistory(
                any(),
                any(Pageable.class)
        );
    }
}