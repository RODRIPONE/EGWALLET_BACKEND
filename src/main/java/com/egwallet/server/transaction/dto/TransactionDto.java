package com.egwallet.server.transaction.dto;

import com.egwallet.server.common.enums.TransactionType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data @Builder
public class TransactionDto {
    private Long id;
    private TransactionType type;
    private BigDecimal amount;
    private String description;
    private String notes;
    private LocalDate date;
    private AccountRef account;
    private CategoryRef category;
    private AccountRef transferToAccount;
    private LocalDateTime createdAt;

    @Data @Builder
    public static class AccountRef {
        private Long id;
        private String name;
        private String type;
        private String color;
    }

    @Data @Builder
    public static class CategoryRef {
        private Long id;
        private String name;
        private String icon;
        private String color;
    }
}
