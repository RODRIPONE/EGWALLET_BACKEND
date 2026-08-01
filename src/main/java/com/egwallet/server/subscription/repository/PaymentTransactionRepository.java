package com.egwallet.server.subscription.repository;

import com.egwallet.server.subscription.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByIdAndUserId(Long id, Long userId);
    List<PaymentTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);
}
