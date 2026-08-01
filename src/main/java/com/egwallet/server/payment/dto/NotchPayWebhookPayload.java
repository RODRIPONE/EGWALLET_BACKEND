package com.egwallet.server.payment.dto;

import lombok.Data;

@Data
public class NotchPayWebhookPayload {
    private String reference;
    private String trxref;
    private String status;
    private String message;
    private String amount;
    private String currency;
}
