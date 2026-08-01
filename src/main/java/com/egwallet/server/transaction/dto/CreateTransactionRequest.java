package com.egwallet.server.transaction.dto;

import com.egwallet.server.common.enums.TransactionType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateTransactionRequest {
    @NotNull(message = "Le type est obligatoire")
    private TransactionType type;

    @NotNull(message = "Le compte est obligatoire")
    private Long accountId;

    private Long categoryId;

    @NotNull(message = "Le montant est obligatoire")
    @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à 0")
    private BigDecimal amount;

    @NotBlank(message = "La description est obligatoire")
    @Size(min = 1, max = 255)
    private String description;

    @Size(max = 500)
    private String notes;

    @NotNull(message = "La date est obligatoire")
    @PastOrPresent(message = "La date ne peut pas être dans le futur")
    private LocalDate date;

    private Long transferToAccountId;
}
