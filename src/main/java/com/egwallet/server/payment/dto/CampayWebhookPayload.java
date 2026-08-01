package com.egwallet.server.payment.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class CampayWebhookPayload {
    private String reference;
    private String status;
    private String amount;
    private String currency;
    private String operator;
    private String phone;
    @JsonProperty("external_reference")
    private String externalReference;
}
