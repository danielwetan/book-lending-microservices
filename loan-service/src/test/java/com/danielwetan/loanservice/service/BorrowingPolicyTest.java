package com.danielwetan.loanservice.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.danielwetan.common.error.LoanErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BorrowingPolicyTest {

    private static final Clock FIXED = Clock.fixed(Instant.parse("2026-03-01T09:00:00Z"), ZoneOffset.UTC);

    private BorrowingPolicy policyWith(int maxBooks, int durationDays, boolean allowOverdue) {
        return new BorrowingPolicy(new BorrowingProperties(maxBooks, durationDays, allowOverdue), FIXED);
    }

    @ParameterizedTest
    @CsvSource({"0", "1", "4"})
    void allowsBorrowWhileUnderTheActiveLoanLimit(long activeLoans) {
        assertThat(policyWith(5, 14, false).rejectionFor(activeLoans, false)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"5", "6", "50"})
    void rejectsBorrowAtOrAboveTheActiveLoanLimit(long activeLoans) {
        assertThat(policyWith(5, 14, false).rejectionFor(activeLoans, false))
                .contains(LoanErrorCode.LOAN_LIMIT_REACHED);
    }

    @Test
    void rejectsBorrowWhenAnyLoanIsOverdue() {
        assertThat(policyWith(5, 14, false).rejectionFor(0, true))
                .contains(LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);
    }

    @Test
    void reportsOverdueBeforeTheLimitWhenBothApply() {
        assertThat(policyWith(1, 14, false).rejectionFor(9, true))
                .contains(LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);
    }

    @Test
    void allowsBorrowWithOverdueLoansWhenConfigurationSaysSo() {
        assertThat(policyWith(5, 14, true).rejectionFor(0, true)).isEqualTo(Optional.empty());
    }

    @Test
    void derivesDueDateFromConfiguredDuration() {
        assertThat(policyWith(5, 14, false).dueDateFor(LocalDate.of(2026, 3, 1)))
                .isEqualTo(LocalDate.of(2026, 3, 15));
    }

    @Test
    void carriesDueDatesAcrossAYearBoundary() {
        assertThat(policyWith(5, 14, false).dueDateFor(LocalDate.of(2025, 12, 28)))
                .isEqualTo(LocalDate.of(2026, 1, 11));
    }

    @Test
    void handlesTheLeapDayWithoutSpecialCasing() {
        assertThat(policyWith(5, 1, false).dueDateFor(LocalDate.of(2028, 2, 28)))
                .isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    void readsTodayFromTheInjectedClock() {
        assertThat(policyWith(5, 14, false).today()).isEqualTo(LocalDate.of(2026, 3, 1));
    }
}
