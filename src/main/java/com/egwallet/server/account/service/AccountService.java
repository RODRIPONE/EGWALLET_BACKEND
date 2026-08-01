package com.egwallet.server.account.service;

import com.egwallet.server.account.dto.*;
import com.egwallet.server.account.entity.Account;
import com.egwallet.server.account.repository.AccountRepository;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.transaction.repository.TransactionRepository;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserService userService;

    // ── LIST ──────────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<AccountDto> getAccounts(Long userId) {
        return accountRepository
                .findByUserIdAndArchivedFalseOrderByIsDefaultDescCreatedAtAsc(userId)
                .stream()
                .map(account -> toDto(account, calculateBalance(account)))
                .toList();
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    @Transactional
    public AccountDto createAccount(Long userId, CreateAccountRequest request) {
        var user = userService.findUserById(userId);

        Account account = Account.builder()
                .user(user)
                .name(request.getName())
                .type(request.getType())
                .initialBalance(request.getInitialBalance())
                .color(request.getColor() != null ? request.getColor() : "#D4AF37")
                .icon(request.getIcon())
                .isDefault(request.isDefault())
                .build();

        if (request.isDefault()) {
            accountRepository.removeDefaultFromOthers(userId, 0L);
        }

        // Si c'est le premier compte, le définir par défaut automatiquement
        boolean hasAccounts = !accountRepository
                .findByUserIdAndArchivedFalseOrderByIsDefaultDescCreatedAtAsc(userId).isEmpty();
        if (!hasAccounts) {
            account.setDefault(true);
        }

        account = accountRepository.save(account);
        return toDto(account, account.getInitialBalance());
    }

    // ── GET BY ID ─────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public AccountDto getAccount(Long userId, Long accountId) {
        Account account = findAccount(userId, accountId);
        return toDto(account, calculateBalance(account));
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    @Transactional
    public AccountDto updateAccount(Long userId, Long accountId, UpdateAccountRequest request) {
        Account account = findAccount(userId, accountId);

        if (request.getName()  != null) account.setName(request.getName());
        if (request.getColor() != null) account.setColor(request.getColor());
        if (request.getIcon()  != null) account.setIcon(request.getIcon());

        account = accountRepository.save(account);
        return toDto(account, calculateBalance(account));
    }

    // ── ARCHIVE ───────────────────────────────────────────────────────────────
    @Transactional
    public void archiveAccount(Long userId, Long accountId) {
        Account account = findAccount(userId, accountId);

        if (account.isDefault()) {
            throw new BadRequestException(
                    "Impossible d'archiver le compte par défaut. " +
                    "Définissez un autre compte par défaut d'abord.",
                    "DEFAULT_ACCOUNT_ARCHIVED");
        }

        account.setArchived(true);
        accountRepository.save(account);
        log.info("Compte archivé : id={}, userId={}", accountId, userId);
    }

    // ── SET DEFAULT ───────────────────────────────────────────────────────────
    @Transactional
    public void setDefaultAccount(Long userId, Long accountId) {
        Account account = findAccount(userId, accountId);
        accountRepository.removeDefaultFromOthers(userId, accountId);
        account.setDefault(true);
        accountRepository.save(account);
    }

    // ── CALCUL DU SOLDE ───────────────────────────────────────────────────────
    public BigDecimal calculateBalance(Account account) {
        BigDecimal income = transactionRepository
                .sumByAccountIdAndType(account.getId(), TransactionType.INCOME);
        BigDecimal expense = transactionRepository
                .sumByAccountIdAndType(account.getId(), TransactionType.EXPENSE);
        BigDecimal transferIn = transactionRepository
                .sumTransferIn(account.getId());
        BigDecimal transferOut = transactionRepository
                .sumTransferOut(account.getId());

        return account.getInitialBalance()
                .add(income)
                .subtract(expense)
                .add(transferIn)
                .subtract(transferOut);
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────
    public Account findAccount(Long userId, Long accountId) {
        return accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Compte introuvable", "ACCOUNT_NOT_FOUND"));
    }

    public static AccountDto toDto(Account account, BigDecimal balance) {
        return AccountDto.builder()
                .id(account.getId())
                .name(account.getName())
                .type(account.getType())
                .balance(balance)
                .initialBalance(account.getInitialBalance())
                .color(account.getColor())
                .icon(account.getIcon())
                .isDefault(account.isDefault())
                .isArchived(account.isArchived())
                .currency(account.getCurrency())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
