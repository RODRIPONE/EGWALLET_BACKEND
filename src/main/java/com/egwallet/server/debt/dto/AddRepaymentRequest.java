package com.egwallet.server.debt.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class AddRepaymentRequest {
    @NotNull @DecimalMin("0.01")
    private BigDecimal amount;

    @NotNull @PastOrPresent
    private LocalDate date;

    @Size(max = 255)
    private String note;
}
