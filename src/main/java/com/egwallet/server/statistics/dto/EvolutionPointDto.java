package com.egwallet.server.statistics.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data @Builder
public class EvolutionPointDto {
    private String label;
    private BigDecimal income;
    private BigDecimal expense;
}
