package com.payflow.payment.service;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.entity.PaymentMethod;
import org.springframework.stereotype.Component;

@Component
public class RazorpayAdapter implements PaymentAdapter {

    private final RazorpayClient razorpayClient;

    public RazorpayAdapter(RazorpayClient razorpayClient) {
        this.razorpayClient = razorpayClient;
    }

    @Override
    public PaymentMethod supportedMethod() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentInitiationResult initiate(PaymentInitiationRequest request) {
        RazorpayClient.RazorpayOrderResponse order = razorpayClient.createOrder(request);
        return new PaymentInitiationResult(
                PaymentInitiationOutcome.CUSTOMER_ACTION_REQUIRED, order.id(), null);
    }

    @Override
    public PaymentProviderStatus verifyStatus(String providerReference) {
        if (providerReference == null || providerReference.isBlank()) {
            return PaymentProviderStatus.UNKNOWN;
        }

        RazorpayClient.RazorpayOrderPaymentsResponse response =
                razorpayClient.fetchPaymentsForOrder(providerReference);

        if (!isComplete(response) || response.items().isEmpty()) {
            return PaymentProviderStatus.UNKNOWN;
        }

        boolean captured = response.items().stream()
                .anyMatch(payment -> "captured".equalsIgnoreCase(payment.status()));
        if (captured) {
            return PaymentProviderStatus.SUCCESS;
        }

        boolean allFailed = response.items().stream()
                .allMatch(payment -> "failed".equalsIgnoreCase(payment.status()));
        if (allFailed) {
            return PaymentProviderStatus.FAILED;
        }

        boolean pending = response.items().stream()
                .allMatch(payment -> "created".equalsIgnoreCase(payment.status())
                        || "authorized".equalsIgnoreCase(payment.status())
                        || "failed".equalsIgnoreCase(payment.status()));
        return pending ? PaymentProviderStatus.PENDING : PaymentProviderStatus.UNKNOWN;
    }

    private boolean isComplete(RazorpayClient.RazorpayOrderPaymentsResponse response) {
        return response != null && response.count() != null && response.count() >= 0
                && response.items() != null && response.count() == response.items().size();
    }
}
