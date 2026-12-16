package com.payflow.wallet.exception;

public class WalletNotFoundException extends IllegalStateException {

    public WalletNotFoundException(String message) {
        super(message);
    }
}
