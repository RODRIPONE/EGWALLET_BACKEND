package com.egwallet.server.debt.service;

import com.egwallet.server.account.service.AccountService;
import com.egwallet.server.common.enums.DebtStatus;
import com.egwallet.server.common.enums.DebtType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.debt.dto.*;
import com.egwallet.server.debt.entity.Debt;
import com.egwallet.server.debt.entity.DebtRepayment;
import com.egwallet.server.debt.repository.DebtRepository;
import com.egwallet.server.debt.repository.DebtRepaymentRepository;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebtService {

    private final DebtRepository debtRepository;
    private final DebtRepaymentRepository repaymentRepository;
    private final UserService userService;
    private final AccountService accountService;

    // ── LIST ──────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public DebtSummaryDto getDebts(Long userId, DebtType type, DebtStatus status, String search) {
        List<Debt> debts = debtRepository.findFiltered(userId, type, status, search);

        BigDecimal totalBorrowed = debts.stream()
                .filter(d -> DebtType.BORROWED.equals(d.getType()))
                .map(Debt::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalLent = debts.stream()
                .filter(d -> DebtType.LENT.equals(d.getType()))
                .map(Debt::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalOverdue = debts.stream()
                .filter(Debt::isOverdue)
                .map(Debt::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return DebtSummaryDto.builder()
                .summary(DebtSummaryDto.Summary.builder()
                        .totalBorrowed(totalBorrowed)
                        .totalLent(totalLent)
                        .totalOverdue(totalOverdue)
                        .build())
                .debts(debts.stream().map(d -> toDto(d, false)).toList())
                .build();
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    @Transactional
    public DebtDto createDebt(Long userId, CreateDebtRequest request) {
        var user = userService.findUserById(userId);

        Debt debt = Debt.builder()
                .user(user)
                .contactName(request.getContactName())
                .contactPhone(request.getContactPhone())
                .type(request.getType())
                .totalAmount(request.getTotalAmount())
                .remainingAmount(request.getTotalAmount())
                .dueDate(request.getDueDate())
                .description(request.getDescription())
                .build();

        if (request.getAccountId() != null) {
            debt.setAccount(accountService.findAccount(userId, request.getAccountId()));
        }

        debt = debtRepository.save(debt);
        log.info("Dette créée : id={}, userId={}, type={}", debt.getId(), userId, debt.getType());
        return toDto(debt, false);
    }

    // ── GET ───────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public DebtDto getDebt(Long userId, Long debtId) {
        return toDto(findDebt(userId, debtId), true);
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    @Transactional
    public DebtDto updateDebt(Long userId, Long debtId, UpdateDebtRequest request) {
        Debt debt = findDebt(userId, debtId);
        if (request.getContactName()  != null) debt.setContactName(request.getContactName());
        if (request.getContactPhone() != null) debt.setContactPhone(request.getContactPhone());
        if (request.getDueDate()      != null) debt.setDueDate(request.getDueDate());
        if (request.getDescription()  != null) debt.setDescription(request.getDescription());
        return toDto(debtRepository.save(debt), false);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    @Transactional
    public void deleteDebt(Long userId, Long debtId) {
        Debt debt = findDebt(userId, debtId);
        debt.setDeletedAt(LocalDateTime.now());
        debtRepository.save(debt);
    }

    // ── ADD REPAYMENT ─────────────────────────────────────────────────────────
    @Transactional
    public Map<String, Object> addRepayment(Long userId, Long debtId, AddRepaymentRequest request) {
        Debt debt = findDebt(userId, debtId);

        if (DebtStatus.PAID.equals(debt.getStatus())) {
            throw new BadRequestException("Cette dette est déjà soldée");
        }

        if (request.getAmount().compareTo(debt.getRemainingAmount()) > 0) {
            throw new BadRequestException(
                    "Le remboursement (" + request.getAmount() +
                    " FCFA) dépasse le montant restant (" + debt.getRemainingAmount() + " FCFA).",
                    "REPAYMENT_EXCEEDS_REMAINING");
        }

        // Enregistrer le remboursement
        DebtRepayment repayment = DebtRepayment.builder()
                .debt(debt)
                .amount(request.getAmount())
                .date(request.getDate())
                .note(request.getNote())
                .build();
        repayment = repaymentRepository.save(repayment);

        // Mettre à jour le montant restant
        debt.setRemainingAmount(debt.getRemainingAmount().subtract(request.getAmount()));

        // Mettre à jour le statut automatiquement
        if (debt.getRemainingAmount().compareTo(BigDecimal.ZERO) == 0) {
            debt.setStatus(DebtStatus.PAID);
        } else if (debt.getRemainingAmount().compareTo(debt.getTotalAmount()) < 0) {
            debt.setStatus(DebtStatus.PARTIAL);
        }

        debtRepository.save(debt);

        DebtDto.RepaymentDto repaymentDto = DebtDto.RepaymentDto.builder()
                .id(repayment.getId())
                .amount(repayment.getAmount())
                .date(repayment.getDate())
                .note(repayment.getNote())
                .build();

        return Map.of(
                "repayment", repaymentDto,
                "debt", Map.of(
                        "remainingAmount", debt.getRemainingAmount(),
                        "status", debt.getStatus().name()
                )
        );
    }

    // ── LIST REPAYMENTS ───────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<DebtDto.RepaymentDto> getRepayments(Long userId, Long debtId) {
        findDebt(userId, debtId);
        return repaymentRepository.findByDebtIdOrderByDateDesc(debtId)
                .stream()
                .map(r -> DebtDto.RepaymentDto.builder()
                        .id(r.getId()).amount(r.getAmount())
                        .date(r.getDate()).note(r.getNote()).build())
                .toList();
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    public Debt findDebt(Long userId, Long debtId) {
        return debtRepository.findByIdAndUserIdAndDeletedAtIsNull(debtId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Dette introuvable"));
    }

    private DebtDto toDto(Debt d, boolean includeRepayments) {
        List<DebtDto.RepaymentDto> repayments = null;
        if (includeRepayments) {
            repayments = repaymentRepository.findByDebtIdOrderByDateDesc(d.getId())
                    .stream()
                    .map(r -> DebtDto.RepaymentDto.builder()
                            .id(r.getId()).amount(r.getAmount())
                            .date(r.getDate()).note(r.getNote()).build())
                    .toList();
        }

        return DebtDto.builder()
                .id(d.getId()).contactName(d.getContactName()).contactPhone(d.getContactPhone())
                .type(d.getType()).totalAmount(d.getTotalAmount())
                .remainingAmount(d.getRemainingAmount()).repaidAmount(d.getRepaidAmount())
                .dueDate(d.getDueDate()).isOverdue(d.isOverdue()).status(d.getStatus())
                .description(d.getDescription()).createdAt(d.getCreatedAt())
                .repayments(repayments)
                .build();
    }
}
