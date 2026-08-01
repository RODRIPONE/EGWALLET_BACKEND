package com.egwallet.server.goal.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateGoalRequest {
    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 1, max = 100)
    private String name;
    private String icon;
    private String color;

    @NotNull @DecimalMin("0.01")
    private BigDecimal targetAmount;

    @DecimalMin("0.0")
    private BigDecimal initialAmount = BigDecimal.ZERO;

    @NotNull @Future(message = "La date limite doit être dans le futur")
    private LocalDate deadline;

    @Size(max = 500)
    private String description;
    private Long linkedAccountId;
}
