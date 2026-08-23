package com.danielwetan.loanservice.client;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
public class BookClient {

    private static final String SERVICE = "book-service";

    private final RestClient client;

    public BookClient(@Qualifier("bookServiceClient") RestClient client) {
        this.client = client;
    }

    @CircuitBreaker(name = SERVICE)
    @Retry(name = SERVICE, fallbackMethod = "unavailable")
    public void reserveCopy(Long bookId) {
        call("/internal/v1/books/" + bookId + "/reserve");
    }

    @CircuitBreaker(name = SERVICE)
    @Retry(name = SERVICE, fallbackMethod = "unavailable")
    public void releaseCopy(Long bookId) {
        call("/internal/v1/books/" + bookId + "/release");
    }

    @CircuitBreaker(name = SERVICE)
    @Retry(name = SERVICE, fallbackMethod = "noReservations")
    public ReservationSnapshot[] outstandingReservations() {
        ResponseEntity<ReservationSnapshot[]> response;
        try {
            response = client.get().uri("/internal/v1/books/reservations")
                    .retrieve().toEntity(ReservationSnapshot[].class);
        } catch (ResourceAccessException unreachable) {
            throw new UpstreamUnavailableException(SERVICE, unreachable.getMessage());
        }
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new UpstreamUnavailableException(SERVICE, "status " + response.getStatusCode());
        }
        return response.getBody() == null ? new ReservationSnapshot[0] : response.getBody();
    }

    private void call(String path) {
        ResponseEntity<Void> response;
        try {
            response = client.post().uri(path).retrieve().toBodilessEntity();
        } catch (ResourceAccessException unreachable) {
            throw new UpstreamUnavailableException(SERVICE, unreachable.getMessage());
        }
        HttpStatusCode status = response.getStatusCode();
        if (status.is2xxSuccessful()) {
            return;
        }
        if (status.value() == 404) {
            throw new BusinessException(LoanErrorCode.BOOK_NOT_FOUND);
        }
        if (status.value() == 409) {
            throw new BusinessException(LoanErrorCode.BOOK_NOT_AVAILABLE);
        }
        throw new UpstreamUnavailableException(SERVICE, "status " + status);
    }

    @SuppressWarnings("unused")
    private void unavailable(Long bookId, UpstreamUnavailableException failure) {
        log.warn("book-service unavailable for bookId={}: {}", bookId, failure.getMessage());
        throw new BusinessException(LoanErrorCode.BOOK_SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unused")
    private void unavailable(Long bookId, CallNotPermittedException breakerOpen) {
        log.warn("book-service breaker is open, failing fast for bookId={}", bookId);
        throw new BusinessException(LoanErrorCode.BOOK_SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unused")
    private ReservationSnapshot[] noReservations(UpstreamUnavailableException failure) {
        log.warn("book-service unavailable while reconciling: {}", failure.getMessage());
        return new ReservationSnapshot[0];
    }

    @SuppressWarnings("unused")
    private ReservationSnapshot[] noReservations(CallNotPermittedException breakerOpen) {
        log.warn("book-service breaker is open, skipping this reconciliation pass");
        return new ReservationSnapshot[0];
    }

    public record ReservationSnapshot(Long bookId, int copiesOut) {
    }
}
