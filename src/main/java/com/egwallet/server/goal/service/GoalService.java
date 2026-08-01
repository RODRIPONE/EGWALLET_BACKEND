package com.egwallet.server.goal.service;

import com.egwallet.server.account.service.AccountService;
import com.egwallet.server.common.enums.GoalStatus;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.goal.dto.*;
import com.egwallet.server.goal.entity.Goal;
import com.egwallet.server.goal.entity.GoalContribution;
import com.egwallet.server.goal.repository.GoalContributionRepository;
import com.egwallet.server.goal.repository.GoalRepository;
import com.egwallet.server.notification.service.NotificationService;
import com.egwallet.server.subscription.service.SubscriptionService;
import com.egwallet.server.transaction.dto.CreateTransactionRequest;
import com.egwallet.server.transaction.service.TransactionService;
import com.egwallet.server.category.repository.CategoryRepository;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoalService {

    private final GoalRepository goalRepository;
    private final GoalContributionRepository contributionRepository;
    private final UserService userService;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final NotificationService notificationService;
    private final SubscriptionService subscriptionService;
    private final CategoryRepository categoryRepository;

    @Value("${app.premium.max-free-goals:3}")
    private int maxFreeGoals;

    // ── LIST ──────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public GoalListResponse getGoals(Long userId, GoalStatus status) {
        List<Goal> goals = goalRepository.findByUserIdAndStatus(userId, status);
        List<GoalDto> goalDtos = goals.stream().map(g -> toDto(g, false)).toList();

        double globalProgress = goalDtos.isEmpty() ? 0 :
                goalDtos.stream().mapToDouble(GoalDto::getProgressPercent).average().orElse(0);

        return GoalListResponse.builder()
                .globalProgress(Math.round(globalProgress * 10.0) / 10.0)
                .goals(goalDtos)
                .build();
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    @Transactional
    public GoalDto createGoal(Long userId, CreateGoalRequest request) {
        // Vérifier la limite FREE
        if (!subscriptionService.isPremium(userId)) {
            long activeGoals = goalRepository.countByUserIdAndStatusAndDeletedAtIsNull(
                    userId, GoalStatus.IN_PROGRESS);
            if (activeGoals >= maxFreeGoals) {
                throw new PremiumRequiredException(
                        "Vous avez atteint la limite de " + maxFreeGoals +
                        " objectifs pour le plan gratuit. Passez à Premium pour en créer plus.");
            }
        }

        var user = userService.findUserById(userId);

        Goal goal = Goal.builder()
                .user(user)
                .name(request.getName())
                .icon(request.getIcon())
                .color(request.getColor())
                .targetAmount(request.getTargetAmount())
                .initialAmount(request.getInitialAmount())
                .currentAmount(request.getInitialAmount())
                .deadline(request.getDeadline())
                .description(request.getDescription())
                .build();

        if (request.getLinkedAccountId() != null) {
            goal.setLinkedAccount(accountService.findAccount(userId, request.getLinkedAccountId()));
        }

        goal = goalRepository.save(goal);
        log.info("Objectif créé : id={}, userId={}", goal.getId(), userId);
        return toDto(goal, false);
    }

    // ── GET ───────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public GoalDto getGoal(Long userId, Long goalId) {
        return toDto(findGoal(userId, goalId), true);
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    @Transactional
    public GoalDto updateGoal(Long userId, Long goalId, UpdateGoalRequest request) {
        Goal goal = findGoal(userId, goalId);
        if (request.getName()        != null) goal.setName(request.getName());
        if (request.getIcon()        != null) goal.setIcon(request.getIcon());
        if (request.getColor()       != null) goal.setColor(request.getColor());
        if (request.getTargetAmount()!= null) goal.setTargetAmount(request.getTargetAmount());
        if (request.getDeadline()    != null) goal.setDeadline(request.getDeadline());
        if (request.getDescription() != null) goal.setDescription(request.getDescription());
        return toDto(goalRepository.save(goal), false);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    @Transactional
    public void deleteGoal(Long userId, Long goalId) {
        Goal goal = findGoal(userId, goalId);
        goal.setStatus(GoalStatus.CANCELLED);
        goal.setDeletedAt(java.time.LocalDateTime.now());
        goalRepository.save(goal);
    }

    // ── ADD CONTRIBUTION ──────────────────────────────────────────────────────
    @Transactional
    public Map<String, Object> addContribution(Long userId, Long goalId,
                                                AddContributionRequest request) {
        Goal goal = findGoal(userId, goalId);

        if (GoalStatus.ACHIEVED.equals(goal.getStatus())) {
            throw new BadRequestException("Cet objectif est déjà atteint");
        }
        if (GoalStatus.CANCELLED.equals(goal.getStatus())) {
            throw new BadRequestException("Cet objectif est annulé");
        }

        // Créer la contribution
        GoalContribution contribution = GoalContribution.builder()
                .goal(goal)
                .amount(request.getAmount())
                .date(request.getDate())
                .note(request.getNote())
                .build();
        contribution = contributionRepository.save(contribution);

        // Mettre à jour le montant courant
        goal.setCurrentAmount(goal.getCurrentAmount().add(request.getAmount()));

        boolean justAchieved = false;

        // Créer une transaction si compte lié
        boolean transactionCreated = false;
        if (goal.getLinkedAccount() != null) {
            Long savingsCategoryId = findSavingsCategoryId(userId);
            CreateTransactionRequest txRequest = new CreateTransactionRequest();
            txRequest.setType(TransactionType.EXPENSE);
            txRequest.setAccountId(goal.getLinkedAccount().getId());
            txRequest.setCategoryId(savingsCategoryId);
            txRequest.setAmount(request.getAmount());
            txRequest.setDescription("Épargne — " + goal.getName());
            txRequest.setDate(request.getDate());
            transactionService.createTransaction(userId, txRequest);
            transactionCreated = true;
        }

        // Vérifier si objectif atteint
        if (goal.isAchieved()) {
            goal.setStatus(GoalStatus.ACHIEVED);
            justAchieved = true;
            notificationService.createGoalAchieved(userId, goal.getName());
            log.info("Objectif atteint : id={}, userId={}", goalId, userId);
        }

        goalRepository.save(goal);

        GoalDto.ContributionDto contributionDto = GoalDto.ContributionDto.builder()
                .id(contribution.getId())
                .amount(contribution.getAmount())
                .date(contribution.getDate())
                .note(contribution.getNote())
                .build();

        Map<String, Object> goalProgress = Map.of(
                "currentAmount", goal.getCurrentAmount(),
                "progressPercent", goal.getProgressPercent(),
                "status", goal.getStatus().name(),
                "monthsRemaining", goal.getMonthsRemaining(),
                "requiredPerMonth", goal.getRequiredPerMonth()
        );

        return Map.of(
                "contribution", contributionDto,
                "goal", goalProgress,
                "transactionCreated", transactionCreated,
                "justAchieved", justAchieved
        );
    }

    // ── LIST CONTRIBUTIONS ────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<GoalDto.ContributionDto> getContributions(Long userId, Long goalId) {
        findGoal(userId, goalId); // Vérifie l'appartenance
        return contributionRepository.findByGoalIdOrderByDateDesc(goalId)
                .stream()
                .map(c -> GoalDto.ContributionDto.builder()
                        .id(c.getId()).amount(c.getAmount())
                        .date(c.getDate()).note(c.getNote()).build())
                .toList();
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    private Goal findGoal(Long userId, Long goalId) {
        return goalRepository.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Objectif introuvable"));
    }

    private Long findSavingsCategoryId(Long userId) {
        // Cherche la catégorie globale "Épargne" (type INCOME) ou la première catégorie INCOME
        return categoryRepository.findAllForUser(userId, TransactionType.INCOME)
                .stream()
                .filter(c -> c.getName().equalsIgnoreCase("Épargne") || c.getName().equalsIgnoreCase("Epargne"))
                .findFirst()
                .or(() -> categoryRepository.findAllForUser(userId, TransactionType.INCOME)
                        .stream().findFirst())
                .map(c -> c.getId())
                .orElseThrow(() -> new com.egwallet.server.common.exception.ResourceNotFoundException(
                        "Catégorie Épargne introuvable. Vérifiez la migration SQL."));
    }

    GoalDto toDto(Goal g, boolean includeContributions) {
        GoalDto.AccountRef linkedRef = null;
        if (g.getLinkedAccount() != null) {
            linkedRef = GoalDto.AccountRef.builder()
                    .id(g.getLinkedAccount().getId())
                    .name(g.getLinkedAccount().getName())
                    .build();
        }

        List<GoalDto.ContributionDto> contributions = null;
        if (includeContributions) {
            contributions = contributionRepository.findByGoalIdOrderByDateDesc(g.getId())
                    .stream()
                    .map(c -> GoalDto.ContributionDto.builder()
                            .id(c.getId()).amount(c.getAmount())
                            .date(c.getDate()).note(c.getNote()).build())
                    .toList();
        }

        return GoalDto.builder()
                .id(g.getId()).name(g.getName()).icon(g.getIcon()).color(g.getColor())
                .targetAmount(g.getTargetAmount()).currentAmount(g.getCurrentAmount())
                .progressPercent(Math.round(g.getProgressPercent() * 10.0) / 10.0)
                .deadline(g.getDeadline()).monthsRemaining(g.getMonthsRemaining())
                .requiredPerMonth(g.getRequiredPerMonth()).status(g.getStatus())
                .description(g.getDescription()).linkedAccount(linkedRef)
                .contributions(contributions)
                .build();
    }
}
