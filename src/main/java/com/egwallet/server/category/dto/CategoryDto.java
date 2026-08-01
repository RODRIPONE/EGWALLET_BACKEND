package com.egwallet.server.category.dto;

import com.egwallet.server.common.enums.TransactionType;
import lombok.Builder;
import lombok.Data;

@Data @Builder
public class CategoryDto {
    private Long id;
    private String name;
    private String icon;
    private String color;
    private TransactionType type;
    private boolean isDefault;
    private boolean isGlobal;
}
