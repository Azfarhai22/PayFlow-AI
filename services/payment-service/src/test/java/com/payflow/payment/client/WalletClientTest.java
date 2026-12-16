package com.payflow.payment.client;

import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import com.payflow.payment.security.ServiceTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class WalletClientTest {

    private static final Long USER_ID = 1L;
    private static final BigDecimal AMOUNT = new BigDecimal("500.00");
    private static final String CURRENCY = "INR";
    private static final String PAYMENT_REFERENCE = "PAY-123";
    private static final String SERVICE_TOKEN = "service-token";

    private MockRestServiceServer mockServer;
    private WalletClient walletClient;
    private ServiceTokenService serviceTokenService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8082");

        mockServer = MockRestServiceServer.bindTo(builder).build();

        serviceTokenService = org.mockito.Mockito.mock(ServiceTokenService.class);

        when(serviceTokenService.generateWalletDebitToken(
                USER_ID,
                PAYMENT_REFERENCE,
                AMOUNT,
                CURRENCY
        )).thenReturn(SERVICE_TOKEN);

        walletClient = new WalletClient(
                builder.build(),
                new tools.jackson.databind.ObjectMapper(),
                serviceTokenService
        );
    }

    @Test
    void shouldSendCorrectWalletDebitRequest() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + SERVICE_TOKEN))
                .andExpect(header("Idempotency-Key", PAYMENT_REFERENCE))
                .andRespond(withSuccess());

        assertDoesNotThrow(() -> walletClient.debit(
                USER_ID,
                AMOUNT,
                CURRENCY,
                PAYMENT_REFERENCE
        ));

        mockServer.verify();
    }

    @Test
    void shouldRejectDebitWhenWalletReturnsBadRequest() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .body("{\"status\":400,\"message\":\"Invalid currency\"}"));

        assertThrows(
                WalletDebitRejectedException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectDebitWhenBalanceIsInsufficient() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("{\"status\":409,\"code\":\"INSUFFICIENT_BALANCE\",\"message\":\"Insufficient wallet balance\"}"));

        assertThrows(
                WalletDebitRejectedException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenConflictResponseIsMalformedJson() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("not-valid-json"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletIsStillProcessing() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("{\"status\":409,\"message\":\"Request is still being processed\"}"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletReturnsServerError() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("{\"message\":\"Unexpected error\"}"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenConnectionFails() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withException(
                        new IOException("Connection timed out")
                ));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectDebitWhenWalletReturnsNotFound() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .body("{\"status\":404,\"message\":\"Wallet not found\"}"));

        assertThrows(
                WalletDebitRejectedException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldGenerateServiceTokenWithCorrectDebitDetails() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withSuccess());

        assertDoesNotThrow(() -> walletClient.debit(
                USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
        ));

        verify(serviceTokenService).generateWalletDebitToken(
                USER_ID,
                PAYMENT_REFERENCE,
                AMOUNT,
                CURRENCY
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletReturnsUnauthorized() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletReturnsForbidden() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/internal/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }
}