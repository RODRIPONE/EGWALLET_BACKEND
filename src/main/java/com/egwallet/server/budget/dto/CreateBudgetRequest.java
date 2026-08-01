package com.egwallet.server.budget.dto;

import com.egwallet.server.common.enums.BudgetPeriod;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateBudgetRequest {
    @NotNull(message = "La catégorie est obligatoire")
    private Long categoryId;

    @NotNull @DecimalMin("0.01")
    private BigDecimal limitAmount;

    @NotNull
    private BudgetPeriod period;

    @Min(1) @Max(100)
    private int alertThreshold = 80;

    @NotNull
    private LocalDate startDate;

    @NotNull
    private LocalDate endDate;
}
