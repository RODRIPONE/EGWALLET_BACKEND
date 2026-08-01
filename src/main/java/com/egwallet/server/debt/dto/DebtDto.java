package com.egwallet.server.debt.dto;

import com.egwallet.server.common.enums.DebtStatus;
import com.egwallet.server.common.enums.DebtType;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data @Builder
public class DebtDto {
    private Long id;
    private String contactName;
    private String contactPhone;
    private DebtType type;
    private BigDecimal totalAmount;
    private BigDecimal remainingAmount;
    private BigDecimal repaidAmount;
    private LocalDate dueDate;
    private boolean isOverdue;
    private DebtStatus status;
    private String description;
    private LocalDateTime createdAt;
    private List<RepaymentDto> repayments;

    @Data @Builder
    public static class RepaymentDto {
        private Long id;
        private BigDecimal amount;
        private LocalDate date;
        private String note;
    }
}
