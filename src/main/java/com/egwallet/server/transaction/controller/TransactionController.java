package com.egwallet.server.transaction.controller;

import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.common.response.PageResponse;
import com.egwallet.server.transaction.dto.*;
import com.egwallet.server.transaction.service.TransactionService;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<TransactionDto>>> getTransactions(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "date,desc") String sort) {
        Long userId = getUserId(ud);
        return ResponseEntity.ok(ApiResponse.success("Transactions récupérées",
                transactionService.getTransactions(userId, type, accountId, categoryId,
                        startDate, endDate, search, page, size, sort)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Object>> create(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody CreateTransactionRequest request) {
        Long userId = getUserId(ud);
        Object result = transactionService.createTransaction(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Transaction créée", result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionDto>> get(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Transaction récupérée",
                transactionService.getTransaction(getUserId(ud), id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TransactionDto>> update(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody UpdateTransactionRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Transaction mise à jour",
                transactionService.updateTransaction(getUserId(ud), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        transactionService.deleteTransaction(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Transaction supprimée"));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<TransactionSummaryDto>> summary(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success("Résumé récupéré",
                transactionService.getSummary(getUserId(ud), startDate, endDate)));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
