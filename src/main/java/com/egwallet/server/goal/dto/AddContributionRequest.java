package com.egwallet.server.goal.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class AddContributionRequest {
    @NotNull @DecimalMin("0.01")
    private BigDecimal amount;

    @NotNull @PastOrPresent
    private LocalDate date;

    @Size(max = 255)
    private String note;
}
