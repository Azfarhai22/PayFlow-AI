package com.payflow.payment.client;

import com.payflow.payment.config.RazorpayProperties;
import com.payflow.payment.service.PaymentInitiationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RazorpayClientTest {
    private RazorpayClient razorpayClient;
    private MockRestServiceServer mockServer;
    private static final String KEY_ID = "rzp_test_123";
    private static final String KEY_SECRET = "test_secret";

    private String expectedAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString(
                (KEY_ID + ":" + KEY_SECRET).getBytes(StandardCharsets.UTF_8));
    }

    @BeforeEach void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.razorpay.com/v1");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RazorpayProperties properties = new RazorpayProperties(
                KEY_ID, KEY_SECRET, "https://api.razorpay.com/v1", "webhook_test_secret");
        razorpayClient = new RazorpayClient(builder.build(), properties);
    }

    @Test void shouldCreateRazorpayOrder() {
        PaymentInitiationRequest request = new PaymentInitiationRequest(
                101L, new BigDecimal("500.00"), "INR", "PAY-123");
        mockServer.expect(requestTo("https://api.razorpay.com/v1/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", expectedAuthorization()))
                .andExpect(content().json("""
                        {"amount":50000,"currency":"INR","receipt":"PAY-123"}
                        """))
                .andRespond(withSuccess("""
                        {"id":"order_123","status":"created","amount":50000,"currency":"INR"}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        var response = razorpayClient.createOrder(request);
        assertEquals("order_123", response.id());
        assertEquals(50000L, response.amount());
        assertEquals("INR", response.currency());
        mockServer.verify();
    }

    @Test void shouldFetchRazorpayPayment() {
        mockServer.expect(requestTo("https://api.razorpay.com/v1/payments/pay_123"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", expectedAuthorization()))
                .andRespond(withSuccess("""
                        {"id":"pay_123","order_id":"order_123","status":"captured",
                         "amount":50000,"currency":"INR"}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        var response = razorpayClient.fetchPayment("pay_123");
        assertEquals("pay_123", response.id());
        assertEquals("order_123", response.orderId());
        assertEquals("captured", response.status());
        mockServer.verify();
    }

    @Test void shouldFetchPaymentsForOrderAndReadCollectionCount() {
        mockServer.expect(requestTo("https://api.razorpay.com/v1/orders/order_123/payments"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", expectedAuthorization()))
                .andRespond(withSuccess("""
                        {"count":1,"items":[
                          {"id":"pay_123","order_id":"order_123","status":"captured",
                           "amount":50000,"currency":"INR"}
                        ]}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        var response = razorpayClient.fetchPaymentsForOrder("order_123");
        assertEquals(1, response.count());
        assertEquals(1, response.items().size());
        assertEquals("pay_123", response.items().getFirst().id());
        mockServer.verify();
    }

    @Test void rejectsOrderPaymentsCollectionWithMismatchedCount() {
        mockServer.expect(requestTo("https://api.razorpay.com/v1/orders/order_123/payments"))
                .andRespond(withSuccess("""
                        {"count":2,"items":[
                          {"id":"pay_123","order_id":"order_123","status":"failed",
                           "amount":50000,"currency":"INR"}
                        ]}
                        """, org.springframework.http.MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class,
                () -> razorpayClient.fetchPaymentsForOrder("order_123"));
        mockServer.verify();
    }

    @Test void shouldRejectBlankPaymentId() {
        assertThrows(IllegalArgumentException.class, () -> razorpayClient.fetchPayment(" "));
    }

    @Test void shouldRejectBlankOrderId() {
        assertThrows(IllegalArgumentException.class, () -> razorpayClient.fetchPaymentsForOrder(" "));
    }
}
