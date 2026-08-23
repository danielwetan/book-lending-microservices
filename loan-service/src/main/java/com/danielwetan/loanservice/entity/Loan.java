package com.danielwetan.loanservice.entity;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.common.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Builder
@Table(name = "loans")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Loan extends BaseEntity {

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "borrowed_at", nullable = false)
    private Instant borrowedAt;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "returned_at")
    private Instant returnedAt;

    public boolean isActive() {
        return returnedAt == null;
    }

    public boolean isOverdueOn(LocalDate today) {
        return isActive() && dueDate.isBefore(today);
    }

    public void markReturned(Instant returnedAt) {
        if (this.returnedAt != null) {
            throw new BusinessException(LoanErrorCode.LOAN_ALREADY_RETURNED);
        }
        this.returnedAt = returnedAt;
    }
}
