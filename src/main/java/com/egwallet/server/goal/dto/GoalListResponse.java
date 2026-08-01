package com.egwallet.server.goal.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;

@Data @Builder
public class GoalListResponse {
    private double globalProgress;
    private List<GoalDto> goals;
}
