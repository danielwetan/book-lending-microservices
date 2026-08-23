package com.danielwetan.loanservice.repository;

import com.danielwetan.loanservice.ApiTestBase;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.danielwetan.loanservice.entity.Loan;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

class LoanRepositoryTest extends ApiTestBase {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");

    @Autowired
    private LoanRepository loans;

    private Loan loan(long memberId, long bookId, LocalDate dueDate, Instant returnedAt) {
        return loans.saveAndFlush(Loan.builder().memberId(memberId).bookId(bookId)
                .borrowedAt(NOW).dueDate(dueDate).returnedAt(returnedAt).build());
    }

    @Test
    void countsOnlyLoansThatHaveNotBeenReturned() {
        loan(1L, 10L, TODAY.plusDays(14), null);
        loan(1L, 11L, TODAY.plusDays(14), NOW);
        loan(2L, 10L, TODAY.plusDays(14), null);

        assertThat(loans.countActiveByMember(1L)).isEqualTo(1);
        assertThat(loans.countActiveByMember(2L)).isEqualTo(1);
    }

    @Test
    void seesAnOverdueLoanOnlyWhileItIsStillOut() {
        loan(1L, 10L, TODAY.minusDays(1), null);

        assertThat(loans.existsOverdueByMember(1L, TODAY)).isTrue();
        assertThat(loans.existsOverdueByMember(2L, TODAY)).isFalse();
    }

    @Test
    void doesNotTreatALoanDueTodayAsOverdue() {
        loan(1L, 10L, TODAY, null);

        assertThat(loans.existsOverdueByMember(1L, TODAY)).isFalse();
    }

    @Test
    void ignoresAnOverdueLoanThatWasReturned() {
        loan(1L, 10L, TODAY.minusDays(30), NOW);

        assertThat(loans.existsOverdueByMember(1L, TODAY)).isFalse();
    }

    @Test
    void refusesTwoActiveLoansOfTheSameBookByTheSameMember() {
        loan(1L, 10L, TODAY.plusDays(14), null);

        assertThatThrownBy(() -> loan(1L, 10L, TODAY.plusDays(14), null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_loans_active_member_book");
    }

    @Test
    void allowsBorrowingTheSameBookAgainAfterItWasReturned() {
        loan(1L, 10L, TODAY.plusDays(14), NOW);

        assertThat(loan(1L, 10L, TODAY.plusDays(14), null).getId()).isNotNull();
    }

    @Test
    void scopesTheSearchToOneMemberOrOpensItToAll() {
        loan(1L, 10L, TODAY.plusDays(14), null);
        loan(2L, 10L, TODAY.plusDays(14), null);

        assertThat(loans.search(false, 1L, false, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(loans.search(true, -1L, false, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);
    }

    @Test
    void filtersOutReturnedLoansWhenAskedForActiveOnly() {
        loan(1L, 10L, TODAY.plusDays(14), null);
        loan(1L, 11L, TODAY.plusDays(14), NOW);

        assertThat(loans.search(false, 1L, true, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(loans.search(false, 1L, false, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);
    }
}
