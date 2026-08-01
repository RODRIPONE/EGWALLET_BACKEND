package com.egwallet.server.statistics.controller;

import com.egwallet.server.account.dto.AccountDto;
import com.egwallet.server.account.service.AccountService;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.goal.dto.GoalDto;
import com.egwallet.server.goal.repository.GoalRepository;
import com.egwallet.server.goal.service.GoalService;
import com.egwallet.server.notification.repository.NotificationRepository;
import com.egwallet.server.statistics.service.StatisticsService;
import com.egwallet.server.transaction.dto.TransactionDto;
import com.egwallet.server.transaction.service.TransactionService;
import com.egwallet.server.user.service.UserService;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final AccountService accountService;
    private final TransactionService transactionService;
    private final StatisticsService statisticsService;
    private final GoalService goalService;
    private final NotificationRepository notificationRepository;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardDto>> getDashboard(
            @AuthenticationPrincipal UserDetails ud) {
        Long userId = userService.findUserByEmail(ud.getUsername()).getId();

        // Comptes actifs
        List<AccountDto> accounts = accountService.getAccounts(userId);

        // Solde total consolidé
        BigDecimal totalBalance = accounts.stream()
                .map(AccountDto::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 5 transactions récentes
        List<TransactionDto> recentTx = transactionService.getRecentTransactions(userId, 5);

        // Objectif principal (premier IN_PROGRESS)
        GoalDto mainGoal = null;
        var goalsResp = goalService.getGoals(userId, null);
        if (!goalsResp.getGoals().isEmpty()) {
            mainGoal = goalsResp.getGoals().get(0);
        }

        // Solde du mois courant
        java.time.LocalDate now = java.time.LocalDate.now();
        java.time.LocalDate monthStart = now.withDayOfMonth(1);
        var summary = statisticsService.getSummary(
                userId,
                com.egwallet.server.common.enums.StatsPeriod.MONTHLY,
                now.getYear(), now.getMonthValue(), null, null, null);

        // Notifications non lues
        long unreadNotifications = notificationRepository.countByUserIdAndReadFalse(userId);

        DashboardDto dashboard = DashboardDto.builder()
                .totalBalance(totalBalance)
                .monthlyIncome(summary.getTotalIncome())
                .monthlyExpense(summary.getTotalExpense())
                .monthlyNet(summary.getNetBalance())
                .accounts(accounts)
                .recentTransactions(recentTx)
                .mainGoal(mainGoal)
                .unreadNotifications(unreadNotifications)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Dashboard récupéré", dashboard));
    }

    @Data @Builder
    public static class DashboardDto {
        private BigDecimal totalBalance;
        private BigDecimal monthlyIncome;
        private BigDecimal monthlyExpense;
        private BigDecimal monthlyNet;
        private List<AccountDto> accounts;
        private List<TransactionDto> recentTransactions;
        private GoalDto mainGoal;
        private long unreadNotifications;
    }
}
