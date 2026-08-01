package com.egwallet.server.statistics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data @Builder
public class StatsSummaryDto {
    private String period;
    private String label;
    private BigDecimal totalIncome;
    private BigDecimal totalExpense;
    private BigDecimal netBalance;
    private double savingsRate;
    private double expenseRatio;
    private String savingsRateComment;
    private BigDecimal totalAccountBalance;
}
