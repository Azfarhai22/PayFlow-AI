package com.payflow.payment.client;

import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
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
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WalletClientTest {

    private static final Long USER_ID = 1L;
    private static final BigDecimal AMOUNT = new BigDecimal("500.00");
    private static final String CURRENCY = "INR";
    private static final String AUTHORIZATION = "Bearer test-token";
    private static final String PAYMENT_REFERENCE = "PAY-123";

    private MockRestServiceServer mockServer;
    private WalletClient walletClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8082");

        mockServer = MockRestServiceServer.bindTo(builder).build();
        walletClient = new WalletClient(
                builder.build(),
                new tools.jackson.databind.ObjectMapper()
        );
    }

    @Test
    void shouldSendCorrectWalletDebitRequest() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", AUTHORIZATION))
                .andExpect(header("Idempotency-Key", PAYMENT_REFERENCE))
                .andRespond(withSuccess());

        assertDoesNotThrow(() -> walletClient.debit(
                USER_ID,
                AMOUNT,
                CURRENCY,
                AUTHORIZATION,
                PAYMENT_REFERENCE
        ));

        mockServer.verify();
    }

    @Test
    void shouldRejectDebitWhenWalletReturnsBadRequest() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .body("{\"status\":400,\"message\":\"Invalid currency\"}"));

        assertThrows(
                WalletDebitRejectedException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectDebitWhenBalanceIsInsufficient() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("{\"status\":409,\"code\":\"INSUFFICIENT_BALANCE\",\"message\":\"Insufficient wallet balance\"}"));

        assertThrows(
                WalletDebitRejectedException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletIsStillProcessing() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("{\"status\":409,\"message\":\"Request is still being processed\"}"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenWalletReturnsServerError() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("{\"message\":\"Unexpected error\"}"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldKeepOutcomeUnknownWhenConnectionFails() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withException(
                        new IOException("Connection timed out")
                ));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }


    @Test
    void shouldKeepOutcomeUnknownWhenConflictHasNoKnownErrorCode() {
        mockServer.expect(requestTo(
                        "http://localhost:8082/api/v1/wallets/1/debit?amount=500.00&currency=INR"
                ))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .body("{\"status\":409,\"message\":\"Request is still being processed\"}"));

        assertThrows(
                WalletOutcomeUnknownException.class,
                () -> walletClient.debit(
                        USER_ID, AMOUNT, CURRENCY, AUTHORIZATION, PAYMENT_REFERENCE
                )
        );

        mockServer.verify();
    }

}
