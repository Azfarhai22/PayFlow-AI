
package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.PaymentMethod;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PaymentRequestHasherTest {

    private final PaymentRequestHasher hasher = new PaymentRequestHasher();

    @Test
    void shouldGenerateSameHashForSameRequest() {
        PaymentRequest first = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        PaymentRequest second = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        assertEquals(hasher.hash(first), hasher.hash(second));
    }

    @Test
    void shouldGenerateSameHashForEquivalentAmounts() {
        PaymentRequest first = new PaymentRequest(
                new java.math.BigDecimal("500.0"),
                "INR",
                "Test payment"
        );

        PaymentRequest second = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        assertEquals(hasher.hash(first), hasher.hash(second));
    }

    @Test
    void shouldGenerateDifferentHashForDifferentAmount() {
        PaymentRequest first = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        PaymentRequest second = new PaymentRequest(
                new java.math.BigDecimal("700.00"),
                "INR",
                "Test payment"
        );

        assertNotEquals(hasher.hash(first), hasher.hash(second));
    }

    @Test
    void shouldGenerateDifferentHashForDifferentDescription() {
        PaymentRequest first = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        PaymentRequest second = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Shopping payment"
        );

        assertNotEquals(hasher.hash(first), hasher.hash(second));
    }
    @Test
    void shouldGenerateDifferentHashForDifferentPaymentMethod() {
        PaymentRequest walletRequest = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment",
                PaymentMethod.WALLET
        );

        PaymentRequest upiRequest = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment",
                PaymentMethod.UPI
        );

        assertNotEquals(hasher.hash(walletRequest), hasher.hash(upiRequest));
    }

    @Test
    void shouldKeepLegacyWalletHashAvailableForExistingIdempotencyRecords() {
        PaymentRequest request = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment"
        );

        assertEquals(hasher.hashLegacy(request), hasher.hashLegacy(request));
    }

    @Test
    void shouldDefaultMissingPaymentMethodToWallet() {
        PaymentRequest request = new PaymentRequest(
                new java.math.BigDecimal("500.00"),
                "INR",
                "Test payment",
                null
        );

        assertEquals(PaymentMethod.WALLET, request.paymentMethod());
    }
}
