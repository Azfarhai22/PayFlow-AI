package com.payflow.payment.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.payflow.payment.config.RazorpayProperties;
import com.payflow.payment.service.PaymentInitiationRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Component
public class RazorpayClient {

    private static final Logger log = LoggerFactory.getLogger(RazorpayClient.class);

    private final RestClient razorpayRestClient;
    private final RazorpayProperties razorpayProperties;

    public RazorpayClient(
            @Qualifier("razorpayRestClient") RestClient razorpayRestClient,
            RazorpayProperties razorpayProperties
    ) {
        this.razorpayRestClient = razorpayRestClient;
        this.razorpayProperties = razorpayProperties;
    }

    public RazorpayOrderResponse createOrder(PaymentInitiationRequest request) {
        long amountInPaise = request.amount().movePointRight(2).longValueExact();
        Map<String, Object> orderRequest = Map.of(
                "amount", amountInPaise,
                "currency", request.currency(),
                "receipt", request.paymentReference()
        );

        try {
            RazorpayOrderResponse response = razorpayRestClient.post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBasicAuth(
                            razorpayProperties.keyId(), razorpayProperties.keySecret()))
                    .body(orderRequest)
                    .retrieve()
                    .body(RazorpayOrderResponse.class);

            if (response == null || response.id() == null || response.id().isBlank()) {
                throw new IllegalStateException(
                        "Razorpay returned an invalid order response");
            }
            return response;

        } catch (RestClientResponseException exception) {
            log.error(
                    "Razorpay order creation rejected. HTTP status: {}, response body: {}",
                    exception.getStatusCode().value(),
                    exception.getResponseBodyAsString()
            );
            throw exception;
        } catch (RestClientException exception) {
            log.error("Razorpay order creation failed due to a client or network error", exception);
            throw exception;
        }
    }

    public RazorpayPaymentResponse fetchPayment(String paymentId) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("Invalid Razorpay payment id");
        }

        RazorpayPaymentResponse response = razorpayRestClient.get()
                .uri("/payments/{paymentId}", paymentId)
                .headers(headers -> headers.setBasicAuth(
                        razorpayProperties.keyId(), razorpayProperties.keySecret()))
                .retrieve()
                .body(RazorpayPaymentResponse.class);

        if (response == null || response.id() == null || response.id().isBlank()) {
            throw new IllegalStateException("Razorpay returned an invalid payment response");
        }
        return response;
    }

    public RazorpayOrderPaymentsResponse fetchPaymentsForOrder(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Invalid Razorpay order id");
        }

        RazorpayOrderPaymentsResponse response = razorpayRestClient.get()
                .uri("/orders/{orderId}/payments", orderId)
                .headers(headers -> headers.setBasicAuth(
                        razorpayProperties.keyId(), razorpayProperties.keySecret()))
                .retrieve()
                .body(RazorpayOrderPaymentsResponse.class);

        if (response == null || response.items() == null || response.count() == null
                || response.count() < 0 || response.count() != response.items().size()) {
            throw new IllegalStateException(
                    "Razorpay returned an incomplete order payments collection");
        }
        return response;
    }

    public record RazorpayOrderResponse(String id, String status, Long amount, String currency) {}

    public record RazorpayPaymentResponse(
            String id,
            @JsonProperty("order_id") String orderId,
            String status,
            Long amount,
            String currency
    ) {}

    public record RazorpayOrderPaymentsResponse(
            Integer count,
            java.util.List<RazorpayPaymentResponse> items
    ) {}
}
