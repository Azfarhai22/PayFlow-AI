package com.payflow.payment.dto;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        String paymentReference,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String description,
        PaymentMethod paymentMethod,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String razorpayKeyId,
        String razorpayOrderId,
        String checkoutUrl
) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getPaymentReference(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getDescription(),
                payment.getPaymentMethod(),
                payment.getCreatedAt(),
                payment.getUpdatedAt(),
                null,
                payment.getProviderReference(),
                null
        );
    }


    public static PaymentResponse from(
            Payment payment,
            String razorpayKeyId
    ) {
        return new PaymentResponse(
                payment.getPaymentReference(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getDescription(),
                payment.getPaymentMethod(),
                payment.getCreatedAt(),
                payment.getUpdatedAt(),
                razorpayKeyId,
                payment.getProviderReference(),
                null
        );
    }

}