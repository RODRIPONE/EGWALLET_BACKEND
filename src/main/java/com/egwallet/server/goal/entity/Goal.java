package com.egwallet.server.goal.entity;

import com.egwallet.server.account.entity.Account;
import com.egwallet.server.common.enums.GoalStatus;
import com.egwallet.server.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity @Table(name = "goals")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Goal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, columnDefinition = "text")
    private String name;

    @Column(length = 50) private String icon;
    @Column(length = 7)  private String color;

    @Column(name = "target_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal targetAmount;

    @Column(name = "current_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal currentAmount = BigDecimal.ZERO;

    @Column(name = "initial_amount", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal initialAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDate deadline;

    @Column(columnDefinition = "text") private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_account_id")
    private Account linkedAccount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private GoalStatus status = GoalStatus.IN_PROGRESS;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at") private LocalDateTime deletedAt;

    public double getProgressPercent() {
        if (targetAmount.compareTo(BigDecimal.ZERO) == 0) return 0;
        return currentAmount.divide(targetAmount, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).doubleValue();
    }

    public long getMonthsRemaining() {
        return Math.max(0, ChronoUnit.MONTHS.between(LocalDate.now(), deadline));
    }

    public BigDecimal getRequiredPerMonth() {
        long months = getMonthsRemaining();
        if (months == 0) return BigDecimal.ZERO;
        BigDecimal remaining = targetAmount.subtract(currentAmount).max(BigDecimal.ZERO);
        return remaining.divide(BigDecimal.valueOf(months), 2, RoundingMode.CEILING);
    }

    public boolean isAchieved() {
        return currentAmount.compareTo(targetAmount) >= 0;
    }
}
