package com.egwallet.server.goal.controller;

import com.egwallet.server.common.enums.GoalStatus;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.goal.dto.*;
import com.egwallet.server.goal.service.GoalService;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/goals")
@RequiredArgsConstructor
public class GoalController {

    private final GoalService goalService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<GoalListResponse>> list(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) GoalStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Objectifs récupérés",
                goalService.getGoals(getUserId(ud), status)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GoalDto>> create(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody CreateGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Objectif créé",
                        goalService.createGoal(getUserId(ud), request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GoalDto>> get(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Objectif récupéré",
                goalService.getGoal(getUserId(ud), id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<GoalDto>> update(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody UpdateGoalRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Objectif mis à jour",
                goalService.updateGoal(getUserId(ud), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        goalService.deleteGoal(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Objectif annulé"));
    }

    @PostMapping("/{id}/contributions")
    public ResponseEntity<ApiResponse<Map<String, Object>>> addContribution(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody AddContributionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Contribution ajoutée",
                        goalService.addContribution(getUserId(ud), id, request)));
    }

    @GetMapping("/{id}/contributions")
    public ResponseEntity<ApiResponse<List<GoalDto.ContributionDto>>> getContributions(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Contributions récupérées",
                goalService.getContributions(getUserId(ud), id)));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
