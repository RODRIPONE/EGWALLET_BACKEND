package com.egwallet.server.statistics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data @Builder
public class BalanceDto {
    private BigDecimal totalBalance;
    private List<AccountBalance> accounts;

    @Data @Builder
    public static class AccountBalance {
        private Long id;
        private String name;
        private String type;
        private BigDecimal balance;
    }
}
