package com.egwallet.server.subscription.dto;

import com.egwallet.server.common.enums.PaymentGateway;
import com.egwallet.server.common.enums.PaymentOperator;
import com.egwallet.server.common.enums.PaymentStatus;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder
public class PaymentTransactionDto {
    private Long id;
    private PaymentGateway gateway;
    private BigDecimal amount;
    private PaymentOperator operator;
    private int durationMonths;
    private PaymentStatus status;
    private LocalDateTime createdAt;
}
