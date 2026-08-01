package com.egwallet.server.debt.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data @Builder
public class DebtSummaryDto {
    private Summary summary;
    private List<DebtDto> debts;

    @Data @Builder
    public static class Summary {
        private BigDecimal totalBorrowed;
        private BigDecimal totalLent;
        private BigDecimal totalOverdue;
    }
}
