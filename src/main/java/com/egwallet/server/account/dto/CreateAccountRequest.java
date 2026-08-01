package com.egwallet.server.account.dto;

import com.egwallet.server.common.enums.AccountType;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CreateAccountRequest {
    @NotBlank(message = "Le nom du compte est obligatoire")
    @Size(min = 1, max = 100, message = "Le nom doit contenir entre 1 et 100 caractères")
    private String name;

    @NotNull(message = "Le type de compte est obligatoire")
    private AccountType type;

    @DecimalMin(value = "0.0", message = "Le solde initial ne peut pas être négatif")
    private BigDecimal initialBalance = BigDecimal.ZERO;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Format de couleur invalide (#RRGGBB)")
    private String color = "#D4AF37";

    private String icon;
    private boolean isDefault = false;
}
