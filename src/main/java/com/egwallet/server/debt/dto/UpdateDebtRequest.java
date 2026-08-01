package com.egwallet.server.debt.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import java.time.LocalDate;

@Data
public class UpdateDebtRequest {
    @Size(min = 1, max = 100)
    private String contactName;
    private String contactPhone;
    private LocalDate dueDate;
    @Size(max = 500)
    private String description;
}
