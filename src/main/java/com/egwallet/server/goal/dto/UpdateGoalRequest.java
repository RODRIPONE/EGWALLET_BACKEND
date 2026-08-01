package com.egwallet.server.goal.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class UpdateGoalRequest {
    @Size(min = 1, max = 100)
    private String name;
    private String icon;
    private String color;
    @DecimalMin("0.01")
    private BigDecimal targetAmount;
    @Future
    private LocalDate deadline;
    @Size(max = 500)
    private String description;
}
