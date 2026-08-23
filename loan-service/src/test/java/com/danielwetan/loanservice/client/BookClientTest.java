package com.danielwetan.loanservice.client;

import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.loanservice.ApiTestBase;
import com.danielwetan.loanservice.UpstreamStubs;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BookClientTest extends ApiTestBase {

    @Autowired
    private BookClient books;

    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    @BeforeEach
    void resetTheBreaker() {
        circuitBreakers.circuitBreaker("book-service").reset();
    }

    @Test
    void passesThroughWhenTheCatalogAnswers() {
        UpstreamStubs.bookIsAvailable(9L);

        books.reserveCopy(9L);

        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
    }

    @Test
    void neverRetriesABusinessRejection() {
        UpstreamStubs.bookHasNoCopies(9L);

        assertThatThrownBy(() -> books.reserveCopy(9L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.BOOK_NOT_AVAILABLE);

        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
    }

    @Test
    void retriesATransportFailureBeforeGivingUp() {
        UpstreamStubs.bookServiceErrors(9L);

        assertThatThrownBy(() -> books.reserveCopy(9L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.BOOK_SERVICE_UNAVAILABLE);

        UpstreamStubs.BOOK_SERVICE.verify(exactly(3), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
    }

    @Test
    void opensTheBreakerOnceEnoughCallsHaveFailed() {
        UpstreamStubs.bookServiceErrors(9L);
        CircuitBreaker breaker = circuitBreakers.circuitBreaker("book-service");

        for (int i = 0; i < 3; i++) {
            try {
                books.reserveCopy(9L);
            } catch (BusinessException ignored) {
                // the breaker state is what this test is about
            }
        }

        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void failsFastWithoutTouchingTheCatalogWhileTheBreakerIsOpen() {
        UpstreamStubs.bookIsAvailable(9L);
        circuitBreakers.circuitBreaker("book-service").transitionToOpenState();

        int callsBefore = UpstreamStubs.BOOK_SERVICE.getAllServeEvents().size();

        assertThatThrownBy(() -> books.reserveCopy(9L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.BOOK_SERVICE_UNAVAILABLE);
        assertThat(UpstreamStubs.BOOK_SERVICE.getAllServeEvents()).hasSize(callsBefore);
    }

    @Test
    void letsTrafficThroughAgainOnceTheBreakerCloses() {
        UpstreamStubs.bookIsAvailable(9L);
        CircuitBreaker breaker = circuitBreakers.circuitBreaker("book-service");
        breaker.transitionToOpenState();
        breaker.transitionToHalfOpenState();
        breaker.transitionToClosedState();

        books.reserveCopy(9L);

        UpstreamStubs.BOOK_SERVICE.verify(exactly(1), postRequestedFor(urlPathEqualTo("/internal/v1/books/9/reserve")));
    }

    @Test
    void reportsAnEmptySnapshotRatherThanFailingReconciliation() {
        UpstreamStubs.reservationsAreUnavailable();

        assertThat(books.outstandingReservations()).isEmpty();
    }
}
