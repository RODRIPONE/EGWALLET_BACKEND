package com.egwallet.server.debt.dto;

import com.egwallet.server.common.enums.DebtType;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateDebtRequest {
    @NotBlank @Size(min = 1, max = 100)
    private String contactName;
    private String contactPhone;

    @NotNull
    private DebtType type;

    @NotNull @DecimalMin("0.01")
    private BigDecimal totalAmount;

    private LocalDate dueDate;

    @Size(max = 500)
    private String description;
    private Long accountId;
}
