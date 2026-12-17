package com.payflow.payment.service;

import com.payflow.payment.entity.PaymentMethod;

import java.math.BigDecimal;

public interface PaymentAdapter {

    PaymentMethod supportedMethod();

    void debit(
            Long userId,
            BigDecimal amount,
            String currency,
            String paymentReference
    );
}
