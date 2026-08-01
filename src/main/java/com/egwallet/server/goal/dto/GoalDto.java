package com.egwallet.server.goal.dto;

import com.egwallet.server.common.enums.GoalStatus;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data @Builder
public class GoalDto {
    private Long id;
    private String name;
    private String icon;
    private String color;
    private BigDecimal targetAmount;
    private BigDecimal currentAmount;
    private double progressPercent;
    private LocalDate deadline;
    private long monthsRemaining;
    private BigDecimal requiredPerMonth;
    private GoalStatus status;
    private String description;
    private AccountRef linkedAccount;
    private List<ContributionDto> contributions;

    @Data @Builder
    public static class AccountRef {
        private Long id;
        private String name;
    }

    @Data @Builder
    public static class ContributionDto {
        private Long id;
        private BigDecimal amount;
        private LocalDate date;
        private String note;
    }
}
