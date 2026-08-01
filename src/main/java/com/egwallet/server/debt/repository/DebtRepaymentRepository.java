package com.egwallet.server.debt.repository;

import com.egwallet.server.debt.entity.DebtRepayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DebtRepaymentRepository extends JpaRepository<DebtRepayment, Long> {
    List<DebtRepayment> findByDebtIdOrderByDateDesc(Long debtId);
}
