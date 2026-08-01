package com.egwallet.server.debt.repository;

import com.egwallet.server.common.enums.DebtStatus;
import com.egwallet.server.common.enums.DebtType;
import com.egwallet.server.debt.entity.Debt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DebtRepository extends JpaRepository<Debt, Long> {

    @Query("""
        SELECT d FROM Debt d WHERE d.user.id = :userId AND d.deletedAt IS NULL
          AND (:type IS NULL OR d.type = :type)
          AND (:status IS NULL OR d.status = :status)
          AND (:search IS NULL OR LOWER(d.contactName) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY d.createdAt DESC
        """)
    List<Debt> findFiltered(@Param("userId") Long userId,
                             @Param("type") DebtType type,
                             @Param("status") DebtStatus status,
                             @Param("search") String search);

    Optional<Debt> findByIdAndUserIdAndDeletedAtIsNull(Long id, Long userId);

    @Query("""
        SELECT d FROM Debt d WHERE d.user.id = :userId
          AND d.deletedAt IS NULL
          AND d.status <> 'PAID'
          AND d.dueDate <= :date
        """)
    List<Debt> findUpcomingDue(@Param("userId") Long userId, @Param("date") LocalDate date);
}
