package com.egwallet.server.budget.dto;

import com.egwallet.server.category.dto.CategoryDto;
import com.egwallet.server.common.enums.BudgetPeriod;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @Builder
public class BudgetDto {
    private Long id;
    private CategoryDto category;
    private BigDecimal limitAmount;
    private BigDecimal spentAmount;
    private BigDecimal remainingAmount;
    private double usagePercent;
    private boolean isAlertTriggered;
    private BudgetPeriod period;
    private int alertThreshold;
    private LocalDate startDate;
    private LocalDate endDate;
}
