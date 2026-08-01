package com.egwallet.server.statistics.service;

import com.egwallet.server.account.repository.AccountRepository;
import com.egwallet.server.account.service.AccountService;
import com.egwallet.server.category.repository.CategoryRepository;
import com.egwallet.server.category.service.CategoryService;
import com.egwallet.server.common.enums.StatsPeriod;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.statistics.dto.*;
import com.egwallet.server.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final CategoryRepository categoryRepository;

    // ── SUMMARY ───────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public StatsSummaryDto getSummary(Long userId, StatsPeriod period,
                                       Integer year, Integer month, Integer week,
                                       LocalDate startDate, LocalDate endDate) {

        LocalDate[] range = resolveDateRange(period, year, month, week, startDate, endDate);
        LocalDate from = range[0];
        LocalDate to = range[1];

        BigDecimal income = transactionRepository.sumByPeriodAndType(
                userId, TransactionType.INCOME, from, to);
        BigDecimal expense = transactionRepository.sumByPeriodAndType(
                userId, TransactionType.EXPENSE, from, to);
        BigDecimal net = income.subtract(expense);

        double savingsRate = income.compareTo(BigDecimal.ZERO) == 0 ? 0 :
                net.divide(income, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue();
        double expenseRatio = 100 - savingsRate;

        BigDecimal totalBalance = getTotalBalance(userId);

        return StatsSummaryDto.builder()
                .period(period.name())
                .label(buildLabel(period, year, month))
                .totalIncome(income)
                .totalExpense(expense)
                .netBalance(net)
                .savingsRate(round2(savingsRate))
                .expenseRatio(round2(Math.max(0, expenseRatio)))
                .savingsRateComment(buildComment(savingsRate))
                .totalAccountBalance(totalBalance)
                .build();
    }

    // ── CATEGORIES ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<CategoryBreakdownDto> getCategoryBreakdown(
            Long userId, StatsPeriod period, Integer year, Integer month,
            Integer week, LocalDate startDate, LocalDate endDate, TransactionType type) {

        LocalDate[] range = resolveDateRange(period, year, month, week, startDate, endDate);

        TransactionType resolvedType = type != null ? type : TransactionType.EXPENSE;
        List<Object[]> rows = transactionRepository.sumByCategoryAndPeriod(
                userId, resolvedType, range[0], range[1]);

        BigDecimal total = rows.stream()
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return rows.stream().map(row -> {
            Long categoryId = (Long) row[0];
            BigDecimal amount = (BigDecimal) row[1];
            double percent = total.compareTo(BigDecimal.ZERO) == 0 ? 0 :
                    amount.divide(total, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100)).doubleValue();

            return CategoryBreakdownDto.builder()
                    .category(categoryService.toDto(categoryService.findById(categoryId)))
                    .totalAmount(amount)
                    .percent(round2(percent))
                    .transactionCount(0L) // Simplifié
                    .build();
        }).collect(Collectors.toList());
    }

    // ── EVOLUTION ─────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<EvolutionPointDto> getEvolution(Long userId, StatsPeriod period,
                                                 Integer year, Integer month,
                                                 Integer week, LocalDate startDate,
                                                 LocalDate endDate) {
        LocalDate[] range = resolveDateRange(period, year, month, week, startDate, endDate);
        List<EvolutionPointDto> points = new ArrayList<>();

        if (StatsPeriod.YEARLY.equals(period)) {
            // 1 point par mois
            for (int m = 1; m <= 12; m++) {
                LocalDate from = LocalDate.of(year, m, 1);
                LocalDate to = from.withDayOfMonth(from.lengthOfMonth());
                BigDecimal inc = transactionRepository.sumByPeriodAndType(userId, TransactionType.INCOME, from, to);
                BigDecimal exp = transactionRepository.sumByPeriodAndType(userId, TransactionType.EXPENSE, from, to);
                String label = from.format(DateTimeFormatter.ofPattern("MMM", Locale.FRENCH));
                label = label.substring(0, 1).toUpperCase() + label.substring(1);
                points.add(EvolutionPointDto.builder().label(label).income(inc).expense(exp).build());
            }
        } else {
            // 1 point par semaine du mois (4 semaines)
            LocalDate cursor = range[0];
            int weekNum = 1;
            while (!cursor.isAfter(range[1])) {
                LocalDate weekEnd = cursor.plusDays(6).isAfter(range[1]) ? range[1] : cursor.plusDays(6);
                BigDecimal inc = transactionRepository.sumByPeriodAndType(userId, TransactionType.INCOME, cursor, weekEnd);
                BigDecimal exp = transactionRepository.sumByPeriodAndType(userId, TransactionType.EXPENSE, cursor, weekEnd);
                points.add(EvolutionPointDto.builder().label("S" + weekNum).income(inc).expense(exp).build());
                cursor = weekEnd.plusDays(1);
                weekNum++;
            }
        }

        return points;
    }

    // ── BALANCE ───────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public BalanceDto getBalance(Long userId) {
        var accounts = accountRepository.findByUserIdAndArchivedFalseOrderByIsDefaultDescCreatedAtAsc(userId);
        List<BalanceDto.AccountBalance> balances = accounts.stream().map(account -> {
            BigDecimal balance = accountService.calculateBalance(account);
            return BalanceDto.AccountBalance.builder()
                    .id(account.getId())
                    .name(account.getName())
                    .type(account.getType().name())
                    .balance(balance)
                    .build();
        }).toList();

        BigDecimal total = balances.stream()
                .map(BalanceDto.AccountBalance::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return BalanceDto.builder().totalBalance(total).accounts(balances).build();
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    private LocalDate[] resolveDateRange(StatsPeriod period, Integer year, Integer month,
                                          Integer week, LocalDate startDate, LocalDate endDate) {
        return switch (period) {
            case MONTHLY -> {
                LocalDate from = LocalDate.of(year, month, 1);
                yield new LocalDate[]{from, from.withDayOfMonth(from.lengthOfMonth())};
            }
            case YEARLY -> new LocalDate[]{
                    LocalDate.of(year, 1, 1),
                    LocalDate.of(year, 12, 31)
            };
            case WEEKLY -> {
                LocalDate from = LocalDate.of(year, 1, 1)
                        .plusWeeks(week != null ? week - 1 : 0);
                yield new LocalDate[]{from, from.plusDays(6)};
            }
            case CUSTOM -> new LocalDate[]{startDate, endDate};
        };
    }

    private BigDecimal getTotalBalance(Long userId) {
        return accountRepository
                .findByUserIdAndArchivedFalseOrderByIsDefaultDescCreatedAtAsc(userId)
                .stream()
                .map(accountService::calculateBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String buildLabel(StatsPeriod period, Integer year, Integer month) {
        if (StatsPeriod.MONTHLY.equals(period) && year != null && month != null) {
            LocalDate date = LocalDate.of(year, month, 1);
            String monthName = date.format(DateTimeFormatter.ofPattern("MMMM", Locale.FRENCH));
            return monthName.substring(0, 1).toUpperCase() + monthName.substring(1) + " " + year;
        }
        if (StatsPeriod.YEARLY.equals(period) && year != null) return "Année " + year;
        return period.name();
    }

    private String buildComment(double savingsRate) {
        if (savingsRate >= 50) return "Excellente gestion — continuez ainsi";
        if (savingsRate >= 30) return "Bonne gestion — quelques optimisations possibles";
        if (savingsRate >= 10) return "Attention à vos dépenses";
        return "Vos dépenses dépassent vos revenus";
    }

    private double round2(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
