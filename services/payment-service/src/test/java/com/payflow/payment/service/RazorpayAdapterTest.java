package com.payflow.payment.service;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.entity.PaymentMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RazorpayAdapterTest {

    private RazorpayClient razorpayClient;
    private RazorpayAdapter razorpayAdapter;

    @BeforeEach
    void setUp() {
        razorpayClient = mock(RazorpayClient.class);
        razorpayAdapter = new RazorpayAdapter(razorpayClient);
    }

    @Test
    void shouldSupportUpiPaymentMethod() {
        assertEquals(PaymentMethod.UPI, razorpayAdapter.supportedMethod());
    }

    @Test
    void shouldReturnSuccessWhenPaymentIsCaptured() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "captured")
                ));

        assertEquals(
                PaymentProviderStatus.SUCCESS,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnFailedWhenAllPaymentsFailed() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "failed"),
                        payment("pay_124", "failed")
                ));

        assertEquals(
                PaymentProviderStatus.FAILED,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnPendingWhenPaymentIsCreated() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "created")
                ));

        assertEquals(
                PaymentProviderStatus.PENDING,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnPendingWhenPaymentIsAuthorized() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "authorized")
                ));

        assertEquals(
                PaymentProviderStatus.PENDING,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnPendingWhenOneAttemptFailedAndAnotherIsCreated() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "failed"),
                        payment("pay_124", "created")
                ));

        assertEquals(
                PaymentProviderStatus.PENDING,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnUnknownWhenNoPaymentsExist() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response());

        assertEquals(
                PaymentProviderStatus.UNKNOWN,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnUnknownWhenPaymentHasUnknownStatus() {
        when(razorpayClient.fetchPaymentsForOrder("order_123"))
                .thenReturn(response(
                        payment("pay_123", "refunded")
                ));

        assertEquals(
                PaymentProviderStatus.UNKNOWN,
                razorpayAdapter.verifyStatus("order_123")
        );
    }

    @Test
    void shouldReturnUnknownForBlankOrderId() {
        assertEquals(
                PaymentProviderStatus.UNKNOWN,
                razorpayAdapter.verifyStatus(" ")
        );

        verifyNoInteractions(razorpayClient);
    }

    private RazorpayClient.RazorpayOrderPaymentsResponse response(
            RazorpayClient.RazorpayPaymentResponse... payments
    ) {
        return new RazorpayClient.RazorpayOrderPaymentsResponse(
                List.of(payments)
        );
    }

    private RazorpayClient.RazorpayPaymentResponse payment(
            String paymentId,
            String status
    ) {
        return new RazorpayClient.RazorpayPaymentResponse(
                paymentId,
                "order_123",
                status,
                50000L,
                "INR"
        );
    }
}