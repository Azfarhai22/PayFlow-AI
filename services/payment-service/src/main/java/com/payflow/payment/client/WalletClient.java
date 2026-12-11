package com.payflow.payment.client;

import com.payflow.payment.exception.WalletDebitRejectedException;
import com.payflow.payment.exception.WalletOutcomeUnknownException;
import com.payflow.payment.security.ServiceTokenService;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

@Component
public class WalletClient {

    private final RestClient walletRestClient;
    private final ObjectMapper objectMapper;
    private final ServiceTokenService serviceTokenService;

    public WalletClient(
            RestClient walletRestClient,
            ObjectMapper objectMapper,
            ServiceTokenService serviceTokenService
    ) {
        this.walletRestClient = walletRestClient;
        this.objectMapper = objectMapper;
        this.serviceTokenService = serviceTokenService;
    }

    public void debit(
            Long userId,
            BigDecimal amount,
            String currency,
            String paymentReference
    ) {
        try {
            String serviceToken = serviceTokenService.generateWalletDebitToken(
                    userId,
                    paymentReference,
                    amount,
                    currency
            );

            walletRestClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/v1/wallets/{userId}/debit")
                            .queryParam("amount", amount)
                            .queryParam("currency", currency)
                            .build(userId))
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + serviceToken
                    )
                    .header("Idempotency-Key", paymentReference)
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            String responseBody = exception.getResponseBodyAsString();

            if (status == 400 || status == 404) {
                throw new WalletDebitRejectedException(
                        "Wallet rejected debit: " + responseBody
                );
            }

            if (status == 409 && hasInsufficientBalanceCode(responseBody)) {
                throw new WalletDebitRejectedException(
                        "Insufficient wallet balance"
                );
            }

            throw new WalletOutcomeUnknownException(
                    "Wallet returned an uncertain response: HTTP " + status
            );

        } catch (ResourceAccessException exception) {
            throw new WalletOutcomeUnknownException(
                    "Unable to confirm wallet debit outcome"
            );
        }
    }

    private boolean hasInsufficientBalanceCode(String responseBody) {
        try {
            JsonNode response = objectMapper.readTree(responseBody);
            JsonNode code = response.get("code");

            return code != null
                    && "INSUFFICIENT_BALANCE".equals(code.asText());

        } catch (RuntimeException exception) {
            return false;
        }
    }
}