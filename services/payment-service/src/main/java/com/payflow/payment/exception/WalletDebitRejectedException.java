
package com.payflow.payment.exception;

public class WalletDebitRejectedException extends RuntimeException {

    public WalletDebitRejectedException(String message) {
        super(message);
    }
}

