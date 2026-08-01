package com.egwallet.server.statistics.controller;

import com.egwallet.server.common.enums.StatsPeriod;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.statistics.dto.*;
import com.egwallet.server.statistics.service.StatisticsService;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;
    private final UserService userService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<StatsSummaryDto>> summary(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam StatsPeriod period,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer week,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success("Résumé récupéré",
                statisticsService.getSummary(getUserId(ud), period,
                        year, month, week, startDate, endDate)));
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryBreakdownDto>>> categories(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam StatsPeriod period,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer week,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) TransactionType type) {
        return ResponseEntity.ok(ApiResponse.success("Catégories récupérées",
                statisticsService.getCategoryBreakdown(getUserId(ud), period,
                        year, month, week, startDate, endDate, type)));
    }

    @GetMapping("/evolution")
    public ResponseEntity<ApiResponse<List<EvolutionPointDto>>> evolution(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam StatsPeriod period,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer week,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success("Évolution récupérée",
                statisticsService.getEvolution(getUserId(ud), period,
                        year, month, week, startDate, endDate)));
    }

    @GetMapping("/balance")
    public ResponseEntity<ApiResponse<BalanceDto>> balance(
            @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(ApiResponse.success("Solde récupéré",
                statisticsService.getBalance(getUserId(ud))));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
