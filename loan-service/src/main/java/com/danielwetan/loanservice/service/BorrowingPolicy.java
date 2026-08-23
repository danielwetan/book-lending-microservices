package com.danielwetan.loanservice.service;

import com.danielwetan.common.error.LoanErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BorrowingPolicy {

    private final BorrowingProperties properties;
    private final Clock clock;

    public Optional<LoanErrorCode> rejectionFor(long activeLoans, boolean hasOverdueLoan) {
        if (hasOverdueLoan && !properties.allowBorrowIfOverdue()) {
            return Optional.of(LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);
        }
        if (activeLoans >= properties.maxBooksPerMember()) {
            return Optional.of(LoanErrorCode.LOAN_LIMIT_REACHED);
        }
        return Optional.empty();
    }

    public LocalDate dueDateFor(LocalDate borrowedOn) {
        return borrowedOn.plusDays(properties.maxLoanDurationDays());
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
