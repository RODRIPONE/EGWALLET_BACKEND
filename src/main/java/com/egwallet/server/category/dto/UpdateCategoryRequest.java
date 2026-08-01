package com.egwallet.server.category.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateCategoryRequest {
    @Size(min = 1, max = 100)
    private String name;
    private String icon;
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Format invalide (#RRGGBB)")
    private String color;
}
