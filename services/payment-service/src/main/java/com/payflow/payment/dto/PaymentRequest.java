package com.payflow.payment.dto;

import com.payflow.payment.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentRequest(

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Digits(integer = 17, fraction = 2,
                message = "Amount can have maximum 2 decimal places")
        BigDecimal amount,

        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "[A-Z]{3}",
                message = "Currency must be a valid 3-letter uppercase code")
        String currency,

        @Size(max = 255, message = "Description cannot exceed 255 characters")
        String description,

        PaymentMethod paymentMethod

) {
    public PaymentRequest {
        if (paymentMethod == null) {
            paymentMethod = PaymentMethod.WALLET;
        }
    }

    /**
     * Keeps source compatibility with existing wallet-only callers.
     */
    public PaymentRequest(BigDecimal amount, String currency, String description) {
        this(amount, currency, description, PaymentMethod.WALLET);
    }
}
