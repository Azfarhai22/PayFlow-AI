package com.payflow.payment.service;

import com.payflow.payment.entity.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentAdapterRegistryTest {

    @Test
    void shouldResolveAdapterByPaymentMethod() {
        PaymentAdapter walletAdapter = mock(PaymentAdapter.class);
        when(walletAdapter.supportedMethod()).thenReturn(PaymentMethod.WALLET);

        PaymentAdapterRegistry registry =
                new PaymentAdapterRegistry(List.of(walletAdapter));

        assertSame(walletAdapter, registry.getRequiredAdapter(PaymentMethod.WALLET));
    }

    @Test
    void shouldRejectPaymentMethodWithoutRegisteredAdapter() {
        PaymentAdapter walletAdapter = mock(PaymentAdapter.class);
        when(walletAdapter.supportedMethod()).thenReturn(PaymentMethod.WALLET);

        PaymentAdapterRegistry registry =
                new PaymentAdapterRegistry(List.of(walletAdapter));

        assertThrows(
                IllegalArgumentException.class,
                () -> registry.getRequiredAdapter(PaymentMethod.UPI)
        );
    }

    @Test
    void shouldRejectDuplicateAdaptersForSameMethod() {
        PaymentAdapter first = mock(PaymentAdapter.class);
        PaymentAdapter second = mock(PaymentAdapter.class);
        when(first.supportedMethod()).thenReturn(PaymentMethod.WALLET);
        when(second.supportedMethod()).thenReturn(PaymentMethod.WALLET);

        assertThrows(
                IllegalStateException.class,
                () -> new PaymentAdapterRegistry(List.of(first, second))
        );
    }
}
