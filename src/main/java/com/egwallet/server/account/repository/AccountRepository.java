package com.egwallet.server.account.repository;

import com.egwallet.server.account.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByUserIdAndArchivedFalseOrderByIsDefaultDescCreatedAtAsc(Long userId);

    Optional<Account> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE Account a SET a.isDefault = false WHERE a.user.id = :userId AND a.id <> :excludeId")
    void removeDefaultFromOthers(Long userId, Long excludeId);

    Optional<Account> findFirstByUserIdAndIsDefaultTrueAndArchivedFalse(Long userId);
}
