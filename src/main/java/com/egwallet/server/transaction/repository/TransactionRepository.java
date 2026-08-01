package com.egwallet.server.transaction.repository;

import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.transaction.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    // ── Trouver par id + userId ───────────────────────────────────────────────
    @Query("SELECT t FROM Transaction t WHERE t.id = :id AND t.user.id = :userId AND t.deletedAt IS NULL")
    Optional<Transaction> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    // ── Liste filtrée + paginée ───────────────────────────────────────────────
    @Query("""
        SELECT t FROM Transaction t
        WHERE t.user.id = :userId
          AND t.deletedAt IS NULL
          AND (:type IS NULL OR t.type = :type)
          AND (:accountId IS NULL OR t.account.id = :accountId)
          AND (:categoryId IS NULL OR t.category.id = :categoryId)
          AND (:startDate IS NULL OR t.date >= :startDate)
          AND (:endDate IS NULL OR t.date <= :endDate)
          AND (:search IS NULL OR LOWER(t.description) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(t.notes) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<Transaction> findAllFiltered(
            @Param("userId") Long userId,
            @Param("type") TransactionType type,
            @Param("accountId") Long accountId,
            @Param("categoryId") Long categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("search") String search,
            Pageable pageable);

    // ── Calcul du solde ───────────────────────────────────────────────────────
    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.account.id = :accountId
          AND t.type = :type
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumByAccountIdAndType(@Param("accountId") Long accountId,
                                     @Param("type") TransactionType type);

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.transferToAccount.id = :accountId
          AND t.type = 'TRANSFER'
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumTransferIn(@Param("accountId") Long accountId);

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.account.id = :accountId
          AND t.type = 'TRANSFER'
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumTransferOut(@Param("accountId") Long accountId);

    // ── Résumé de période ─────────────────────────────────────────────────────
    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.type = :type
          AND t.date BETWEEN :startDate AND :endDate
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumByPeriodAndType(
            @Param("userId") Long userId,
            @Param("type") TransactionType type,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.account.id = :accountId
          AND t.type = :type
          AND t.category.id = :categoryId
          AND t.date BETWEEN :startDate AND :endDate
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumByAccountCategoryAndPeriod(
            @Param("accountId") Long accountId,
            @Param("type") TransactionType type,
            @Param("categoryId") Long categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // ── Budget : dépenses d'une catégorie sur une période ────────────────────
    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.category.id = :categoryId
          AND t.type = 'EXPENSE'
          AND t.date BETWEEN :startDate AND :endDate
          AND t.deletedAt IS NULL
        """)
    BigDecimal sumExpensesByCategoryAndPeriod(
            @Param("userId") Long userId,
            @Param("categoryId") Long categoryId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // ── Statistiques catégories ───────────────────────────────────────────────
    @Query("""
        SELECT t.category.id, COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.id = :userId
          AND t.type = :type
          AND t.date BETWEEN :startDate AND :endDate
          AND t.deletedAt IS NULL
          AND t.category IS NOT NULL
        GROUP BY t.category.id
        ORDER BY SUM(t.amount) DESC
        """)
    java.util.List<Object[]> sumByCategoryAndPeriod(
            @Param("userId") Long userId,
            @Param("type") TransactionType type,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // ── Soft delete ───────────────────────────────────────────────────────────
    @Modifying
    @Query("UPDATE Transaction t SET t.deletedAt = CURRENT_TIMESTAMP WHERE t.id = :id")
    void softDelete(@Param("id") Long id);

    @Modifying
    @Query("""
        UPDATE Transaction t SET t.deletedAt = CURRENT_TIMESTAMP
        WHERE (t.account.id = :accountId AND t.transferToAccount.id = :toAccountId
               OR t.account.id = :toAccountId AND t.transferToAccount.id = :accountId)
          AND t.type = 'TRANSFER'
          AND t.deletedAt IS NULL
          AND t.date = :date
          AND t.amount = :amount
        """)
    void softDeleteTransferPair(
            @Param("accountId") Long accountId,
            @Param("toAccountId") Long toAccountId,
            @Param("date") LocalDate date,
            @Param("amount") BigDecimal amount);

    // ── Transactions récentes pour le dashboard ───────────────────────────────
    @Query("""
        SELECT t FROM Transaction t
        WHERE t.user.id = :userId
          AND t.deletedAt IS NULL
          AND t.type <> 'TRANSFER'
        ORDER BY t.date DESC, t.createdAt DESC
        """)
    java.util.List<Transaction> findRecentByUserId(
            @Param("userId") Long userId, Pageable pageable);
}
