package com.egwallet.server.subscription.dto;

import com.egwallet.server.common.enums.PaymentGateway;
import com.egwallet.server.common.enums.PaymentOperator;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class InitiatePaymentRequest {
    @NotNull
    private PaymentGateway gateway;

    @NotBlank
    @Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Numéro de téléphone invalide")
    private String phone;

    @NotNull
    private PaymentOperator operator;

    @Min(1) @Max(12)
    private int durationMonths = 1;
}
