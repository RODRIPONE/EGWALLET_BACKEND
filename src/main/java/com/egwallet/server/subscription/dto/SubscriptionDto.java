package com.egwallet.server.subscription.dto;

import com.egwallet.server.common.enums.SubscriptionPlan;
import com.egwallet.server.common.enums.SubscriptionStatus;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDate;
import java.util.Map;

@Data @Builder
public class SubscriptionDto {
    private SubscriptionPlan plan;
    private SubscriptionStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private Long daysRemaining;
    private Map<String, Object> features;
}
