package com.egwallet.server.budget.service;

import com.egwallet.server.budget.dto.*;
import com.egwallet.server.budget.entity.Budget;
import com.egwallet.server.budget.repository.BudgetRepository;
import com.egwallet.server.category.entity.Category;
import com.egwallet.server.category.service.CategoryService;
import com.egwallet.server.common.enums.BudgetPeriod;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.transaction.repository.TransactionRepository;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryService categoryService;
    private final TransactionRepository transactionRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<BudgetDto> getBudgets(Long userId, BudgetPeriod period) {
        List<Budget> budgets = period != null
                ? budgetRepository.findByUserIdAndPeriod(userId, period)
                : budgetRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return budgets.stream().map(b -> toDto(b, userId)).toList();
    }

    @Transactional
    public BudgetDto createBudget(Long userId, CreateBudgetRequest request) {
        Category category = categoryService.findById(request.getCategoryId());
        if (!TransactionType.EXPENSE.equals(category.getType())) {
            throw new BadRequestException(
                    "Un budget ne peut être créé que pour une catégorie de type DÉPENSE",
                    "CATEGORY_MUST_BE_EXPENSE");
        }
        if (!budgetRepository.findOverlapping(userId, request.getCategoryId(),
                request.getStartDate(), request.getEndDate()).isEmpty()) {
            throw new ConflictException(
                    "Un budget existe déjà pour cette catégorie sur cette période",
                    "BUDGET_ALREADY_EXISTS");
        }
        Budget budget = Budget.builder()
                .user(userService.findUserById(userId)).category(category)
                .limitAmount(request.getLimitAmount()).period(request.getPeriod())
                .alertThreshold(request.getAlertThreshold())
                .startDate(request.getStartDate()).endDate(request.getEndDate()).build();
        return toDto(budgetRepository.save(budget), userId);
    }

    @Transactional(readOnly = true)
    public BudgetDto getBudget(Long userId, Long budgetId) {
        return toDto(findBudget(userId, budgetId), userId);
    }

    @Transactional
    public BudgetDto updateBudget(Long userId, Long budgetId, UpdateBudgetRequest request) {
        Budget budget = findBudget(userId, budgetId);
        if (request.getLimitAmount()    != null) budget.setLimitAmount(request.getLimitAmount());
        if (request.getAlertThreshold() != null) budget.setAlertThreshold(request.getAlertThreshold());
        return toDto(budgetRepository.save(budget), userId);
    }

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        budgetRepository.delete(findBudget(userId, budgetId));
    }

    private Budget findBudget(Long userId, Long budgetId) {
        return budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget introuvable"));
    }

    private BudgetDto toDto(Budget b, Long userId) {
        BigDecimal spent = transactionRepository.sumExpensesByCategoryAndPeriod(
                userId, b.getCategory().getId(), b.getStartDate(), b.getEndDate());
        BigDecimal remaining = b.getLimitAmount().subtract(spent).max(BigDecimal.ZERO);
        double usage = b.getLimitAmount().compareTo(BigDecimal.ZERO) == 0 ? 0 :
                spent.divide(b.getLimitAmount(), 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue();
        return BudgetDto.builder()
                .id(b.getId()).category(categoryService.toDto(b.getCategory()))
                .limitAmount(b.getLimitAmount()).spentAmount(spent)
                .remainingAmount(remaining).usagePercent(usage)
                .isAlertTriggered(usage >= b.getAlertThreshold())
                .period(b.getPeriod()).alertThreshold(b.getAlertThreshold())
                .startDate(b.getStartDate()).endDate(b.getEndDate()).build();
    }
}
