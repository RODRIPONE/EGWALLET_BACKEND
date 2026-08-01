package com.egwallet.server.statistics.dto;

import com.egwallet.server.category.dto.CategoryDto;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data @Builder
public class CategoryBreakdownDto {
    private CategoryDto category;
    private BigDecimal totalAmount;
    private double percent;
    private long transactionCount;
}
