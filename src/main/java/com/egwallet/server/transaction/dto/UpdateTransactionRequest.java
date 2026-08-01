package com.egwallet.server.transaction.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class UpdateTransactionRequest {
    @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à 0")
    private BigDecimal amount;

    @Size(min = 1, max = 255)
    private String description;

    @Size(max = 500)
    private String notes;

    @PastOrPresent(message = "La date ne peut pas être dans le futur")
    private LocalDate date;

    private Long categoryId;
    private Long accountId;
}
