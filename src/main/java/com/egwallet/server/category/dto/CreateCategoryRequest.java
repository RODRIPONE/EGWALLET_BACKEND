package com.egwallet.server.category.dto;

import com.egwallet.server.common.enums.TransactionType;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CreateCategoryRequest {
    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 1, max = 100)
    private String name;

    @NotBlank(message = "L'icône est obligatoire")
    private String icon;

    @NotBlank(message = "La couleur est obligatoire")
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Format invalide (#RRGGBB)")
    private String color;

    @NotNull(message = "Le type est obligatoire")
    private TransactionType type;
}
