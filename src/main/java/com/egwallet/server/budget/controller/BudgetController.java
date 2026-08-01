package com.egwallet.server.budget.controller;

import com.egwallet.server.budget.dto.*;
import com.egwallet.server.budget.service.BudgetService;
import com.egwallet.server.common.enums.BudgetPeriod;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BudgetDto>>> list(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) BudgetPeriod period) {
        return ResponseEntity.ok(ApiResponse.success("Budgets récupérés",
                budgetService.getBudgets(getUserId(ud), period)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BudgetDto>> create(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody CreateBudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Budget créé",
                        budgetService.createBudget(getUserId(ud), request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetDto>> get(
            @AuthenticationPrincipal UserDetails ud, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Budget récupéré",
                budgetService.getBudget(getUserId(ud), id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetDto>> update(
            @AuthenticationPrincipal UserDetails ud, @PathVariable Long id,
            @Valid @RequestBody UpdateBudgetRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Budget mis à jour",
                budgetService.updateBudget(getUserId(ud), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud, @PathVariable Long id) {
        budgetService.deleteBudget(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Budget supprimé"));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
