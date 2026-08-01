package com.egwallet.server.goal.repository;

import com.egwallet.server.common.enums.GoalStatus;
import com.egwallet.server.goal.entity.Goal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface GoalRepository extends JpaRepository<Goal, Long> {
    @Query("SELECT g FROM Goal g WHERE g.user.id = :userId AND g.deletedAt IS NULL AND (:status IS NULL OR g.status = :status) ORDER BY g.createdAt DESC")
    List<Goal> findByUserIdAndStatus(@Param("userId") Long userId, @Param("status") GoalStatus status);

    Optional<Goal> findByIdAndUserIdAndDeletedAtIsNull(Long id, Long userId);

    long countByUserIdAndStatusAndDeletedAtIsNull(Long userId, GoalStatus status);
}
