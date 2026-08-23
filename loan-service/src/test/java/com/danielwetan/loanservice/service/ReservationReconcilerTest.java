package com.danielwetan.loanservice.service;

import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.danielwetan.loanservice.ApiTestBase;
import com.danielwetan.loanservice.UpstreamStubs;
import com.danielwetan.loanservice.entity.Loan;
import com.danielwetan.loanservice.repository.LoanRepository;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReservationReconcilerTest extends ApiTestBase {

    @Autowired
    private ReservationReconciler reconciler;

    @Autowired
    private LoanRepository loans;

    private void givenActiveLoan(long bookId, long memberId) {
        loans.saveAndFlush(Loan.builder().bookId(bookId).memberId(memberId)
                .borrowedAt(Instant.parse("2026-03-01T09:00:00Z"))
                .dueDate(LocalDate.of(2026, 3, 15)).build());
    }

    @Test
    void returnsACopyThatIsReservedWithNoLoanBehindIt() {
        UpstreamStubs.reservationsAre("[{\"bookId\":9,\"copiesOut\":1}]");
        UpstreamStubs.bookIsAvailable(9L);

        assertThat(reconciler.run()).isEqualTo(1);
        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void leavesReservationsAloneWhenEveryCopyHasALoan() {
        givenActiveLoan(9L, 1L);
        givenActiveLoan(9L, 2L);
        UpstreamStubs.reservationsAre("[{\"bookId\":9,\"copiesOut\":2}]");
        UpstreamStubs.bookIsAvailable(9L);

        assertThat(reconciler.run()).isZero();
        UpstreamStubs.BOOK_SERVICE.verify(exactly(0), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void releasesOnlyTheDifferenceWhenSomeCopiesAreLegitimatelyOut() {
        givenActiveLoan(9L, 1L);
        UpstreamStubs.reservationsAre("[{\"bookId\":9,\"copiesOut\":3}]");
        UpstreamStubs.bookIsAvailable(9L);

        assertThat(reconciler.run()).isEqualTo(2);
        UpstreamStubs.BOOK_SERVICE.verify(exactly(2), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void ignoresReturnedLoansWhenCountingWhatShouldBeOut() {
        loans.saveAndFlush(Loan.builder().bookId(9L).memberId(1L)
                .borrowedAt(Instant.parse("2026-03-01T09:00:00Z"))
                .dueDate(LocalDate.of(2026, 3, 15))
                .returnedAt(Instant.parse("2026-03-02T09:00:00Z")).build());
        UpstreamStubs.reservationsAre("[{\"bookId\":9,\"copiesOut\":1}]");
        UpstreamStubs.bookIsAvailable(9L);

        assertThat(reconciler.run()).isEqualTo(1);
    }

    @Test
    void doesNothingWhenTheCatalogCannotBeReached() {
        UpstreamStubs.reservationsAreUnavailable();

        assertThat(reconciler.run()).isZero();
    }

    @Test
    void neverInventsReservationsWhenTheCatalogShowsFewerCopiesOutThanLoans() {
        givenActiveLoan(9L, 1L);
        givenActiveLoan(9L, 2L);
        UpstreamStubs.reservationsAre("[{\"bookId\":9,\"copiesOut\":1}]");
        UpstreamStubs.bookIsAvailable(9L);

        assertThat(reconciler.run()).isZero();
        UpstreamStubs.BOOK_SERVICE.verify(exactly(0), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }
}
