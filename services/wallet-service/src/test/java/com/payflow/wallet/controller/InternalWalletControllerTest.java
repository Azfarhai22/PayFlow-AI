package com.payflow.wallet.controller;

import com.payflow.wallet.config.SecurityConfig;
import com.payflow.wallet.entity.Wallet;
import com.payflow.wallet.exception.WalletNotFoundException;
import com.payflow.wallet.idempotency.IdempotencyService;
import com.payflow.wallet.security.JwtService;
import com.payflow.wallet.security.ServiceJwtService;
import com.payflow.wallet.service.WalletService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalWalletController.class)
@Import(SecurityConfig.class)
class InternalWalletControllerTest {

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

    private Claims claims;

    @BeforeEach
    void setUp() {

        claims = mock(Claims.class);

        when(claims.get("userId", Long.class))
                .thenReturn(101L);

        when(claims.get("paymentReference", String.class))
                .thenReturn("PAY-123");

        when(claims.get("amount", String.class))
                .thenReturn("100.00");

        when(claims.get("currency", String.class))
                .thenReturn("INR");

        when(serviceJwtService.validateWalletDebitToken("valid-token"))
                .thenReturn(claims);
    }

    private org.springframework.test.web.servlet.request
            .MockHttpServletRequestBuilder validDebitRequest() {

        return post("/internal/v1/wallets/101/debit")
                .param("amount", "100.00")
                .param("currency", "INR")
                .header("Idempotency-Key", "PAY-123")
                .header("Authorization", "Bearer valid-token");
    }

    @Test
    void debitWallet_missingServiceToken_returnsUnauthorized()
            throws Exception {

        mockMvc.perform(
                post("/internal/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "PAY-123")
        ).andExpect(status().isUnauthorized());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_invalidServiceToken_returnsUnauthorized()
            throws Exception {

        when(serviceJwtService.validateWalletDebitToken("invalid-token"))
                .thenThrow(new IllegalArgumentException("Invalid token"));

        mockMvc.perform(
                post("/internal/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "PAY-123")
                        .header("Authorization", "Bearer invalid-token")
        ).andExpect(status().isUnauthorized());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_userAccessToken_returnsUnauthorized()
            throws Exception {

        when(serviceJwtService.validateWalletDebitToken("user-access-token"))
                .thenThrow(new IllegalArgumentException("Invalid service token"));

        mockMvc.perform(
                post("/internal/v1/wallets/101/debit")
                        .param("amount", "100.00")
                        .param("currency", "INR")
                        .header("Idempotency-Key", "PAY-123")
                        .header("Authorization", "Bearer user-access-token")
        ).andExpect(status().isUnauthorized());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_userIdMismatch_returnsForbidden()
            throws Exception {

        when(claims.get("userId", Long.class))
                .thenReturn(999L);

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isForbidden());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_paymentReferenceMismatch_returnsForbidden()
            throws Exception {

        when(claims.get("paymentReference", String.class))
                .thenReturn("PAY-999");

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isForbidden());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_amountMismatch_returnsForbidden()
            throws Exception {

        when(claims.get("amount", String.class))
                .thenReturn("200.00");

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isForbidden());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_currencyMismatch_returnsForbidden()
            throws Exception {

        when(claims.get("currency", String.class))
                .thenReturn("USD");

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isForbidden());

        verifyNoInteractions(walletService);
        verifyNoInteractions(idempotencyService);
    }

    @Test
    void debitWallet_validServiceToken_executesDebitSuccessfully()
            throws Exception {

        Wallet expectedWallet = new Wallet(
                101L,
                new BigDecimal("900.00"),
                "INR"
        );

        when(idempotencyService.generateRequestHash(
                eq("DEBIT"),
                eq(101L),
                eq(new BigDecimal("100.00")),
                eq("INR")
        )).thenReturn("request-hash");

        when(idempotencyService.executeIdempotently(
                eq(101L),
                eq("PAY-123"),
                eq("request-hash"),
                any(Supplier.class),
                eq(Wallet.class)
        )).thenAnswer(invocation -> {
            Supplier<?> operation = invocation.getArgument(3);
            return operation.get();
        });

        when(walletService.debitWallet(
                101L,
                new BigDecimal("100.00"),
                "INR"
        )).thenReturn(expectedWallet);

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isOk());

        verify(walletService, times(1)).debitWallet(
                101L,
                new BigDecimal("100.00"),
                "INR"
        );

        verify(idempotencyService, times(1)).executeIdempotently(
                eq(101L),
                eq("PAY-123"),
                eq("request-hash"),
                any(Supplier.class),
                eq(Wallet.class)
        );
    }

    @Test
    void debitWallet_walletNotFound_returnsNotFound()
            throws Exception {

        when(idempotencyService.generateRequestHash(
                eq("DEBIT"),
                eq(101L),
                eq(new BigDecimal("100.00")),
                eq("INR")
        )).thenReturn("request-hash");

        when(idempotencyService.executeIdempotently(
                eq(101L),
                eq("PAY-123"),
                eq("request-hash"),
                any(Supplier.class),
                eq(Wallet.class)
        )).thenAnswer(invocation -> {
            Supplier<?> operation = invocation.getArgument(3);
            return operation.get();
        });

        when(walletService.debitWallet(
                101L,
                new BigDecimal("100.00"),
                "INR"
        )).thenThrow(new WalletNotFoundException(
                "Wallet not found for user: 101"
        ));

        mockMvc.perform(validDebitRequest())
                .andExpect(status().isNotFound());

        verify(walletService).debitWallet(
                101L,
                new BigDecimal("100.00"),
                "INR"
        );
    }
}