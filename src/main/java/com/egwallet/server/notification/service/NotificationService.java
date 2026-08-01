package com.egwallet.server.notification.service;

import com.egwallet.server.budget.entity.Budget;
import com.egwallet.server.common.enums.NotificationType;
import com.egwallet.server.common.exception.ResourceNotFoundException;
import com.egwallet.server.common.response.PageResponse;
import com.egwallet.server.notification.dto.NotificationDto;
import com.egwallet.server.notification.entity.Notification;
import com.egwallet.server.notification.repository.NotificationRepository;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserService userService;
    private final FcmService fcmService;

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> getNotifications(Long userId, Boolean isRead, int page, int size) {
        var pageable = PageRequest.of(page, size);
        var result = notificationRepository.findByUserId(userId, isRead, pageable);
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);
        return PageResponse.of(result.map(this::toDto));
    }

    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        Notification notification = findNotification(userId, notificationId);
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(Long userId) {
        notificationRepository.markAllAsRead(userId);
    }

    @Transactional
    public void delete(Long userId, Long notificationId) {
        notificationRepository.delete(findNotification(userId, notificationId));
    }

    // ── Création des notifications internes ───────────────────────────────────

    @Transactional
    public void createBudgetAlert(Long userId, Budget budget, BigDecimal spent, double usagePercent) {
        String title = "Budget " + budget.getCategory().getName() + " !";
        String message = String.format("Vous avez utilisé %.0f%% de votre budget %s (%.0f / %.0f FCFA).",
                usagePercent, budget.getCategory().getName(),
                spent.doubleValue(), budget.getLimitAmount().doubleValue());
        createAndPush(userId, NotificationType.BUDGET_ALERT, title, message);
    }

    @Transactional
    public void createGoalAchieved(Long userId, String goalName) {
        String title = "Objectif atteint ! 🎉";
        String message = "Félicitations ! Vous avez atteint votre objectif \"" + goalName + "\".";
        createAndPush(userId, NotificationType.GOAL_ACHIEVED, title, message);
    }

    @Transactional
    public void createDebtReminder(Long userId, String contactName, BigDecimal amount, int daysLeft) {
        String title = "Rappel dette";
        String message = String.format("Votre dette de %.0f FCFA envers %s est due dans %d jour(s).",
                amount.doubleValue(), contactName, daysLeft);
        createAndPush(userId, NotificationType.DEBT_REMINDER, title, message);
    }

    @Transactional
    public void createPaymentSuccess(Long userId, String endDate) {
        String title = "Premium activé ✅";
        String message = "Votre abonnement Premium est actif jusqu'au " + endDate + ".";
        createAndPush(userId, NotificationType.PAYMENT_SUCCESS, title, message);
    }

    @Transactional
    public void createWeeklySummary(Long userId, BigDecimal income, BigDecimal expense) {
        String title = "Bilan de la semaine";
        String message = String.format("Revenus : %.0f FCFA | Dépenses : %.0f FCFA | Solde : %.0f FCFA",
                income.doubleValue(), expense.doubleValue(),
                income.subtract(expense).doubleValue());
        createAndPush(userId, NotificationType.WEEKLY_SUMMARY, title, message);
    }

    @Transactional
    public void createMonthlySummary(Long userId, String month, BigDecimal income, BigDecimal expense) {
        String title = "Bilan de " + month;
        String message = String.format("Revenus : %.0f FCFA | Dépenses : %.0f FCFA | Solde : %.0f FCFA",
                income.doubleValue(), expense.doubleValue(),
                income.subtract(expense).doubleValue());
        createAndPush(userId, NotificationType.MONTHLY_SUMMARY, title, message);
    }

    // ── Utilitaires ───────────────────────────────────────────────────────────

    private void createAndPush(Long userId, NotificationType type, String title, String message) {
        var user = userService.findUserById(userId);
        Notification notification = Notification.builder()
                .user(user).type(type).title(title).message(message).build();
        notificationRepository.save(notification);
        fcmService.sendNotification(userId, title, message);
    }

    private Notification findNotification(Long userId, Long notificationId) {
        return notificationRepository.findById(notificationId)
                .filter(n -> n.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Notification introuvable"));
    }

    public NotificationDto toDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId()).type(n.getType()).title(n.getTitle())
                .message(n.getMessage()).isRead(n.isRead())
                .createdAt(n.getCreatedAt()).build();
    }
}
