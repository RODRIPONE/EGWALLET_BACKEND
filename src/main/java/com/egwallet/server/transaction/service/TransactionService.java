package com.egwallet.server.transaction.service;

import com.egwallet.server.account.entity.Account;
import com.egwallet.server.account.service.AccountService;
import com.egwallet.server.budget.service.BudgetAlertService;
import com.egwallet.server.category.service.CategoryService;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.common.response.PageResponse;
import com.egwallet.server.transaction.dto.*;
import com.egwallet.server.transaction.entity.Transaction;
import com.egwallet.server.transaction.repository.TransactionRepository;
import com.egwallet.server.user.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final UserService userService;
    private final BudgetAlertService budgetAlertService;

    @Autowired
    public TransactionService(
            TransactionRepository transactionRepository,
            AccountService accountService,
            CategoryService categoryService,
            UserService userService,
            @Lazy BudgetAlertService budgetAlertService) {
        this.transactionRepository = transactionRepository;
        this.accountService = accountService;
        this.categoryService = categoryService;
        this.userService = userService;
        this.budgetAlertService = budgetAlertService;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionDto> getTransactions(
            Long userId, TransactionType type, Long accountId, Long categoryId,
            LocalDate startDate, LocalDate endDate, String search,
            int page, int size, String sort) {

        String[] sortParts = sort.split(",");
        Sort sortObj = sortParts.length == 2 && sortParts[1].equalsIgnoreCase("asc")
                ? Sort.by(Sort.Direction.ASC, sortParts[0])
                : Sort.by(Sort.Direction.DESC, sortParts[0]);

        Pageable pageable = PageRequest.of(page, size, sortObj);
        var pageResult = transactionRepository.findAllFiltered(
                userId, type, accountId, categoryId, startDate, endDate, search, pageable);

        return PageResponse.of(pageResult.map(this::toDto));
    }

    @Transactional
    public Object createTransaction(Long userId, CreateTransactionRequest request) {
        validateRequest(request);
        if (TransactionType.TRANSFER.equals(request.getType())) {
            return createTransfer(userId, request);
        }
        return createSingleTransaction(userId, request);
    }

    private TransactionDto createSingleTransaction(Long userId, CreateTransactionRequest request) {
        var user = userService.findUserById(userId);
        var account = accountService.findAccount(userId, request.getAccountId());
        var category = categoryService.findById(request.getCategoryId());

        Transaction tx = Transaction.builder()
                .user(user).account(account).category(category)
                .type(request.getType()).amount(request.getAmount())
                .description(request.getDescription()).notes(request.getNotes())
                .date(request.getDate()).build();

        tx = transactionRepository.save(tx);

        if (TransactionType.EXPENSE.equals(request.getType())) {
            budgetAlertService.checkBudgetAlert(userId, category.getId());
        }

        return toDto(tx);
    }

    private Map<String, TransactionDto> createTransfer(Long userId, CreateTransactionRequest request) {
        var user = userService.findUserById(userId);
        var sourceAccount = accountService.findAccount(userId, request.getAccountId());
        var destAccount = accountService.findAccount(userId, request.getTransferToAccountId());

        BigDecimal sourceBalance = accountService.calculateBalance(sourceAccount);
        if (sourceBalance.compareTo(request.getAmount()) < 0) {
            throw new BusinessException(
                    "Solde insuffisant pour effectuer ce transfert",
                    "INSUFFICIENT_BALANCE",
                    org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY);
        }

        Transaction source = Transaction.builder()
                .user(user).account(sourceAccount).transferToAccount(destAccount)
                .type(TransactionType.TRANSFER).amount(request.getAmount())
                .description(request.getDescription()).notes(request.getNotes())
                .date(request.getDate()).build();

        Transaction destination = Transaction.builder()
                .user(user).account(destAccount).transferToAccount(sourceAccount)
                .type(TransactionType.TRANSFER).amount(request.getAmount())
                .description(request.getDescription()).notes(request.getNotes())
                .date(request.getDate()).build();

        source = transactionRepository.save(source);
        destination = transactionRepository.save(destination);

        return Map.of("source", toDto(source), "destination", toDto(destination));
    }

    @Transactional(readOnly = true)
    public TransactionDto getTransaction(Long userId, Long transactionId) {
        return toDto(findTransaction(userId, transactionId));
    }

    @Transactional
    public TransactionDto updateTransaction(Long userId, Long transactionId,
                                             UpdateTransactionRequest request) {
        Transaction tx = findTransaction(userId, transactionId);

        if (tx.isTransfer()) {
            throw new BadRequestException(
                    "Impossible de modifier directement un transfert",
                    "CANNOT_CHANGE_TRANSFER_TYPE");
        }

        if (request.getAmount()      != null) tx.setAmount(request.getAmount());
        if (request.getDescription() != null) tx.setDescription(request.getDescription());
        if (request.getNotes()       != null) tx.setNotes(request.getNotes());
        if (request.getDate()        != null) tx.setDate(request.getDate());

        if (request.getCategoryId() != null) {
            tx.setCategory(categoryService.findById(request.getCategoryId()));
        }
        if (request.getAccountId() != null) {
            tx.setAccount(accountService.findAccount(userId, request.getAccountId()));
        }

        return toDto(transactionRepository.save(tx));
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction tx = findTransaction(userId, transactionId);

        if (tx.isTransfer()) {
            transactionRepository.softDeleteTransferPair(
                    tx.getAccount().getId(),
                    tx.getTransferToAccount().getId(),
                    tx.getDate(), tx.getAmount());
        } else {
            transactionRepository.softDelete(transactionId);
        }
    }

    @Transactional(readOnly = true)
    public TransactionSummaryDto getSummary(Long userId, LocalDate startDate, LocalDate endDate) {
        BigDecimal income = transactionRepository.sumByPeriodAndType(
                userId, TransactionType.INCOME, startDate, endDate);
        BigDecimal expense = transactionRepository.sumByPeriodAndType(
                userId, TransactionType.EXPENSE, startDate, endDate);

        return TransactionSummaryDto.builder()
                .totalIncome(income).totalExpense(expense)
                .netBalance(income.subtract(expense)).build();
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> getRecentTransactions(Long userId, int limit) {
        return transactionRepository.findRecentByUserId(userId, PageRequest.of(0, limit))
                .stream().map(this::toDto).toList();
    }

    private void validateRequest(CreateTransactionRequest request) {
        if (TransactionType.TRANSFER.equals(request.getType())) {
            if (request.getTransferToAccountId() == null) {
                throw new BadRequestException("Le compte destination est obligatoire pour un transfert");
            }
            if (request.getAccountId().equals(request.getTransferToAccountId())) {
                throw new BadRequestException("Les comptes source et destination doivent être différents");
            }
        } else {
            if (request.getCategoryId() == null) {
                throw new BadRequestException("La catégorie est obligatoire");
            }
        }
    }

    private Transaction findTransaction(Long userId, Long transactionId) {
        return transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transaction introuvable", "TRANSACTION_NOT_FOUND"));
    }

    public TransactionDto toDto(Transaction t) {
        TransactionDto.AccountRef accountRef = TransactionDto.AccountRef.builder()
                .id(t.getAccount().getId()).name(t.getAccount().getName())
                .type(t.getAccount().getType().name()).color(t.getAccount().getColor()).build();

        TransactionDto.CategoryRef categoryRef = null;
        if (t.getCategory() != null) {
            categoryRef = TransactionDto.CategoryRef.builder()
                    .id(t.getCategory().getId()).name(t.getCategory().getName())
                    .icon(t.getCategory().getIcon()).color(t.getCategory().getColor()).build();
        }

        TransactionDto.AccountRef transferRef = null;
        if (t.getTransferToAccount() != null) {
            transferRef = TransactionDto.AccountRef.builder()
                    .id(t.getTransferToAccount().getId()).name(t.getTransferToAccount().getName())
                    .type(t.getTransferToAccount().getType().name())
                    .color(t.getTransferToAccount().getColor()).build();
        }

        return TransactionDto.builder()
                .id(t.getId()).type(t.getType()).amount(t.getAmount())
                .description(t.getDescription()).notes(t.getNotes()).date(t.getDate())
                .account(accountRef).category(categoryRef).transferToAccount(transferRef)
                .createdAt(t.getCreatedAt()).build();
    }
}
