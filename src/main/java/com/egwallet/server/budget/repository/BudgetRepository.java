package com.egwallet.server.budget.repository;

import com.egwallet.server.budget.entity.Budget;
import com.egwallet.server.common.enums.BudgetPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT b FROM Budget b WHERE b.user.id = :userId AND b.period = :period ORDER BY b.createdAt DESC")
    List<Budget> findByUserIdAndPeriod(@Param("userId") Long userId, @Param("period") BudgetPeriod period);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    @Query("""
        SELECT b FROM Budget b WHERE b.user.id = :userId
          AND b.category.id = :categoryId
          AND ((b.startDate <= :endDate AND b.endDate >= :startDate))
        """)
    List<Budget> findOverlapping(@Param("userId") Long userId,
                                  @Param("categoryId") Long categoryId,
                                  @Param("startDate") LocalDate startDate,
                                  @Param("endDate") LocalDate endDate);

    @Query("SELECT b FROM Budget b WHERE b.user.id = :userId AND b.category.id = :categoryId AND b.startDate <= :date AND b.endDate >= :date")
    List<Budget> findActiveByUserAndCategory(@Param("userId") Long userId,
                                              @Param("categoryId") Long categoryId,
                                              @Param("date") LocalDate date);
}
