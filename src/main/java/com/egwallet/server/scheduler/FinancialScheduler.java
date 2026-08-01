package com.egwallet.server.scheduler;

import com.egwallet.server.auth.repository.OtpCodeRepository;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.debt.entity.Debt;
import com.egwallet.server.debt.repository.DebtRepository;
import com.egwallet.server.notification.service.NotificationService;
import com.egwallet.server.subscription.service.SubscriptionService;
import com.egwallet.server.transaction.repository.TransactionRepository;
import com.egwallet.server.user.entity.User;
import com.egwallet.server.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class FinancialScheduler {

    private final UserRepository userRepository;
    private final DebtRepository debtRepository;
    private final TransactionRepository transactionRepository;
    private final NotificationService notificationService;
    private final OtpCodeRepository otpCodeRepository;
    private final SubscriptionService subscriptionService;

    // ── Rappels dettes : chaque jour à 08h00 ─────────────────────────────────
    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void checkDebtReminders() {
        log.info("[SCHEDULER] Vérification des rappels de dettes");
        LocalDate in3Days = LocalDate.now().plusDays(3);
        List<User> activeUsers = userRepository.findAll().stream()
                .filter(u -> u.isActive() && u.getDeletedAt() == null)
                .toList();

        activeUsers.forEach(user -> {
            List<Debt> upcomingDebts = debtRepository.findUpcomingDue(user.getId(), in3Days);
            upcomingDebts.forEach(debt -> {
                long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), debt.getDueDate());
                if (daysLeft >= 0 && daysLeft <= 3) {
                    notificationService.createDebtReminder(
                            user.getId(),
                            debt.getContactName(),
                            debt.getRemainingAmount(),
                            (int) daysLeft
                    );
                }
            });
        });
    }

    // ── Bilan hebdomadaire : chaque lundi à 07h00 ─────────────────────────────
    @Scheduled(cron = "0 0 7 * * MON")
    @Transactional
    public void sendWeeklySummary() {
        log.info("[SCHEDULER] Envoi des bilans hebdomadaires");
        LocalDate endDate = LocalDate.now().minusDays(1);
        LocalDate startDate = endDate.minusDays(6);

        List<User> users = userRepository.findAll().stream()
                .filter(u -> u.isActive() && u.getDeletedAt() == null)
                .toList();

        users.forEach(user -> {
            try {
                BigDecimal income = transactionRepository.sumByPeriodAndType(
                        user.getId(), TransactionType.INCOME, startDate, endDate);
                BigDecimal expense = transactionRepository.sumByPeriodAndType(
                        user.getId(), TransactionType.EXPENSE, startDate, endDate);

                if (income.compareTo(BigDecimal.ZERO) > 0 || expense.compareTo(BigDecimal.ZERO) > 0) {
                    notificationService.createWeeklySummary(user.getId(), income, expense);
                }
            } catch (Exception e) {
                log.warn("Erreur bilan hebdo userId={} : {}", user.getId(), e.getMessage());
            }
        });
    }

    // ── Bilan mensuel : 1er du mois à 07h00 ──────────────────────────────────
    @Scheduled(cron = "0 0 7 1 * *")
    @Transactional
    public void sendMonthlySummary() {
        log.info("[SCHEDULER] Envoi des bilans mensuels");
        LocalDate lastMonthEnd = LocalDate.now().minusDays(1);
        LocalDate lastMonthStart = lastMonthEnd.withDayOfMonth(1);

        String monthName = lastMonthStart.format(
                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH));
        monthName = monthName.substring(0, 1).toUpperCase() + monthName.substring(1);

        final String month = monthName;

        List<User> users = userRepository.findAll().stream()
                .filter(u -> u.isActive() && u.getDeletedAt() == null)
                .toList();

        users.forEach(user -> {
            try {
                BigDecimal income = transactionRepository.sumByPeriodAndType(
                        user.getId(), TransactionType.INCOME, lastMonthStart, lastMonthEnd);
                BigDecimal expense = transactionRepository.sumByPeriodAndType(
                        user.getId(), TransactionType.EXPENSE, lastMonthStart, lastMonthEnd);

                notificationService.createMonthlySummary(user.getId(), month, income, expense);
            } catch (Exception e) {
                log.warn("Erreur bilan mensuel userId={} : {}", user.getId(), e.getMessage());
            }
        });
    }

    // ── Expiration abonnements : chaque nuit à 00h00 ──────────────────────────
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void expireSubscriptions() {
        log.info("[SCHEDULER] Vérification des abonnements expirés");
        subscriptionService.expireSubscriptions();
    }

    // ── Nettoyage OTP : chaque nuit à 02h00 ──────────────────────────────────
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void cleanExpiredOtps() {
        log.info("[SCHEDULER] Nettoyage des codes OTP expirés");
        otpCodeRepository.deleteExpired(LocalDateTime.now());
    }
}
