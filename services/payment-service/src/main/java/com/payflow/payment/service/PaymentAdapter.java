package com.payflow.payment.service;

import com.payflow.payment.entity.PaymentMethod;

public interface PaymentAdapter {

    PaymentMethod supportedMethod();

    PaymentInitiationResult initiate(
            PaymentInitiationRequest request
    );

    PaymentProviderStatus verifyStatus(
            String providerReference
    );
}