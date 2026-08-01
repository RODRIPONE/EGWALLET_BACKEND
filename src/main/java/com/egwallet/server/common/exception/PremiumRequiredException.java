package com.egwallet.server.common.exception;

import org.springframework.http.HttpStatus;

public class PremiumRequiredException extends BusinessException {
    public PremiumRequiredException(String message) {
        super(message, "PREMIUM_REQUIRED", HttpStatus.PAYMENT_REQUIRED);
    }
}
