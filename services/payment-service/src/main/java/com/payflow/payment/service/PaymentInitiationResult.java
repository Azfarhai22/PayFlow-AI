package com.payflow.payment.service;

public record PaymentInitiationResult(
        PaymentInitiationOutcome outcome,
        String providerReference,
        String checkoutUrl
) {
}