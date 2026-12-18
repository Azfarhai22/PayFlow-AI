package com.payflow.payment.service;

import java.math.BigDecimal;

public record PaymentInitiationRequest(
        Long userId,
        BigDecimal amount,
        String currency,
        String paymentReference
) {
}