package com.payflow.payment.service;

import com.payflow.payment.entity.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PaymentAdapterRegistry {

    private final Map<PaymentMethod, PaymentAdapter> adapters =
            new EnumMap<>(PaymentMethod.class);

    public PaymentAdapterRegistry(List<PaymentAdapter> paymentAdapters) {
        for (PaymentAdapter adapter : paymentAdapters) {
            PaymentAdapter previous = adapters.put(
                    adapter.supportedMethod(),
                    adapter
            );

            if (previous != null) {
                throw new IllegalStateException(
                        "Multiple adapters registered for payment method: "
                                + adapter.supportedMethod()
                );
            }
        }
    }

    public PaymentAdapter getRequiredAdapter(PaymentMethod paymentMethod) {
        PaymentAdapter adapter = adapters.get(paymentMethod);

        if (adapter == null) {
            throw new IllegalArgumentException(
                    "Payment method " + paymentMethod + " is not enabled yet"
            );
        }

        return adapter;
    }
}
