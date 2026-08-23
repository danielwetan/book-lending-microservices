package com.danielwetan.loanservice;

import com.danielwetan.loanservice.UpstreamStubs;
import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.github.tomakehurst.wiremock.client.WireMock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;


class LoanFlowTest extends ApiTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private ResponseEntity<LoanResponse> borrowAsAlice(long bookId) {
        return asAlice().postForEntity("/api/v1/loans", new BorrowBookRequest(bookId, 1L), LoanResponse.class);
    }

    @Test
    void borrowingReservesUpstreamAndStampsTheDueDateFromConfiguration() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);

        ResponseEntity<LoanResponse> loan = borrowAsAlice(9L);

        assertThat(loan.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(loan.getBody().dueDate()).isEqualTo(LocalDate.of(2026, 3, 15));
        UpstreamStubs.BOOK_SERVICE.verify(exactly(1),
                postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
    }

    @Test
    void passesTheCorrelationIdOnToTheUpstreamServices() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);

        borrowAsAlice(9L);

        UpstreamStubs.BOOK_SERVICE.verify(postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve"))
                .withHeader("X-Request-Id", WireMock.matching(".+")));
    }

    @Test
    void surfacesAnEmptyShelfAsAConflict() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookHasNoCopies(9L);

        ResponseEntity<ProblemDetail> response = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_NOT_AVAILABLE");
        assertThat(jdbc.queryForObject("select count(*) from loans", Long.class)).isZero();
    }

    @Test
    void surfacesAnUnknownBookAsNotFound() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookDoesNotExist(9L);

        ResponseEntity<ProblemDetail> response = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_NOT_FOUND");
    }

    @Test
    void surfacesAnUnknownMemberAsNotFound() {
        UpstreamStubs.memberDoesNotExist(2L);

        ResponseEntity<ProblemDetail> response = asLibrarian()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 2L), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getProperties()).containsEntry("code", "MEMBER_NOT_FOUND");
    }

    @Test
    void reportsTheCatalogBeingDownAsServiceUnavailable() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookServiceIsDown(9L);

        ResponseEntity<ProblemDetail> response = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_SERVICE_UNAVAILABLE");
        assertThat(jdbc.queryForObject("select count(*) from loans", Long.class)).isZero();
    }

    @Test
    void handsTheCopyBackWhenTheSameBookIsBorrowedTwice() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);
        borrowAsAlice(9L);

        ResponseEntity<ProblemDetail> second = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class);

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getBody().getProperties()).containsEntry("code", "DUPLICATE_ACTIVE_LOAN");
        UpstreamStubs.BOOK_SERVICE.verify(exactly(2), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void refusesToBorrowPastTheConfiguredLimit() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);
        UpstreamStubs.bookIsAvailable(10L);
        UpstreamStubs.bookIsAvailable(11L);
        borrowAsAlice(9L);
        borrowAsAlice(10L);

        ResponseEntity<ProblemDetail> third = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(11L, 1L), ProblemDetail.class);

        assertThat(third.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(third.getBody().getProperties()).containsEntry("code", "LOAN_LIMIT_REACHED");
        UpstreamStubs.BOOK_SERVICE.verify(exactly(0), postRequestedFor(urlPathEqualTo("/internal/v1/books/11/reserve")));
    }

    @Test
    void refusesToBorrowWhileALoanIsOverdue() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);
        UpstreamStubs.bookIsAvailable(10L);
        Long loanId = borrowAsAlice(9L).getBody().id();
        jdbc.update("update loans set due_date = ? where id = ?", LocalDate.of(2026, 2, 20), loanId);

        ResponseEntity<ProblemDetail> blocked = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(10L, 1L), ProblemDetail.class);

        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(blocked.getBody().getProperties()).containsEntry("code", "MEMBER_HAS_OVERDUE_LOAN");
    }

    @Test
    void returningReleasesTheCopyUpstream() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);
        Long loanId = borrowAsAlice(9L).getBody().id();

        ResponseEntity<LoanResponse> returned = asAlice()
                .postForEntity("/api/v1/loans/" + loanId + "/return", null, LoanResponse.class);

        assertThat(returned.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(returned.getBody().returnedAt()).isNotNull();
        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void refusesToReturnTwiceAndReleasesOnlyOnce() {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        UpstreamStubs.bookIsAvailable(9L);
        Long loanId = borrowAsAlice(9L).getBody().id();
        asAlice().postForEntity("/api/v1/loans/" + loanId + "/return", null, LoanResponse.class);

        ResponseEntity<ProblemDetail> again = asAlice()
                .postForEntity("/api/v1/loans/" + loanId + "/return", null, ProblemDetail.class);

        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(again.getBody().getProperties()).containsEntry("code", "LOAN_ALREADY_RETURNED");
        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/release")));
    }

    @Test
    void refusesAnAccountWithNoMemberRecord() {
        UpstreamStubs.accountIsNotLinked("alice@example.com");

        ResponseEntity<ProblemDetail> response = asAlice()
                .postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getProperties()).containsEntry("code", "MEMBER_ACCOUNT_NOT_LINKED");
    }

    @Test
    void rejectsAnonymousCallers() {
        assertThat(rest.postForEntity("/api/v1/loans", new BorrowBookRequest(9L, 1L), ProblemDetail.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
