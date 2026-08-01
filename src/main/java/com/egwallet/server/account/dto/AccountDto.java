package com.egwallet.server.account.dto;

import com.egwallet.server.common.enums.AccountType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class AccountDto {
    private Long id;
    private String name;
    private AccountType type;
    private BigDecimal balance;
    private BigDecimal initialBalance;
    private String color;
    private String icon;
    private boolean isDefault;
    private boolean isArchived;
    private String currency;
    private LocalDateTime createdAt;
}
