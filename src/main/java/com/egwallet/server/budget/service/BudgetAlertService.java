package com.egwallet.server.budget.service;

import com.egwallet.server.budget.entity.Budget;
import com.egwallet.server.budget.repository.BudgetRepository;
import com.egwallet.server.notification.service.NotificationService;
import com.egwallet.server.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetAlertService {

    private final BudgetRepository budgetRepository;
    private final TransactionRepository transactionRepository;
    private final NotificationService notificationService;

    public void checkBudgetAlert(Long userId, Long categoryId) {
        List<Budget> activeBudgets = budgetRepository.findActiveByUserAndCategory(
                userId, categoryId, LocalDate.now());

        for (Budget budget : activeBudgets) {
            BigDecimal spent = transactionRepository.sumExpensesByCategoryAndPeriod(
                    userId, categoryId, budget.getStartDate(), budget.getEndDate());

            if (budget.getLimitAmount().compareTo(BigDecimal.ZERO) == 0) continue;

            double usagePercent = spent.divide(budget.getLimitAmount(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).doubleValue();

            if (usagePercent >= budget.getAlertThreshold()) {
                notificationService.createBudgetAlert(userId, budget, spent, usagePercent);
                log.info("Alerte budget : userId={}, categoryId={}, usage={}%",
                        userId, categoryId, usagePercent);
            }
        }
    }
}
