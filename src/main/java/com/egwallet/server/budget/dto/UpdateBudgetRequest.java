package com.egwallet.server.budget.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class UpdateBudgetRequest {
    @DecimalMin("0.01")
    private BigDecimal limitAmount;

    @Min(1) @Max(100)
    private Integer alertThreshold;
}
