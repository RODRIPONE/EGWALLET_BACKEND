package com.egwallet.server.debt.controller;

import com.egwallet.server.common.enums.DebtStatus;
import com.egwallet.server.common.enums.DebtType;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.debt.dto.*;
import com.egwallet.server.debt.service.DebtService;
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
@RequestMapping("/api/v1/debts")
@RequiredArgsConstructor
public class DebtController {

    private final DebtService debtService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<DebtSummaryDto>> list(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) DebtType type,
            @RequestParam(required = false) DebtStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success("Dettes récupérées",
                debtService.getDebts(getUserId(ud), type, status, search)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DebtDto>> create(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody CreateDebtRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Dette créée",
                        debtService.createDebt(getUserId(ud), request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DebtDto>> get(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Dette récupérée",
                debtService.getDebt(getUserId(ud), id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<DebtDto>> update(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody UpdateDebtRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Dette mise à jour",
                debtService.updateDebt(getUserId(ud), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        debtService.deleteDebt(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Dette supprimée"));
    }

    @PostMapping("/{id}/repayments")
    public ResponseEntity<ApiResponse<Map<String, Object>>> addRepayment(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody AddRepaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Remboursement enregistré",
                        debtService.addRepayment(getUserId(ud), id, request)));
    }

    @GetMapping("/{id}/repayments")
    public ResponseEntity<ApiResponse<List<DebtDto.RepaymentDto>>> getRepayments(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Remboursements récupérés",
                debtService.getRepayments(getUserId(ud), id)));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
