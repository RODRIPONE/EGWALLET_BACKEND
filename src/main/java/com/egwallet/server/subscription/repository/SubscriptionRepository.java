package com.egwallet.server.subscription.repository;

import com.egwallet.server.subscription.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    Optional<Subscription> findByUserId(Long userId);

    @Query("SELECT s FROM Subscription s WHERE s.plan = 'PREMIUM' AND s.status = 'ACTIVE' AND s.endDate < :today")
    List<Subscription> findExpiredPremium(@Param("today") LocalDate today);
}
