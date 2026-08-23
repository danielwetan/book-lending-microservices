package com.danielwetan.loanservice.service;

import com.danielwetan.loanservice.client.BookClient;
import com.danielwetan.loanservice.metrics.LendingMetrics;
import com.danielwetan.loanservice.repository.ActiveLoanCount;
import com.danielwetan.loanservice.repository.LoanRepository;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationReconciler {

    private final BookClient books;
    private final LoanRepository loans;
    private final LendingMetrics metrics;
    private final ReconciliationProperties properties;

    @Scheduled(fixedDelayString = "${booklending.reconciliation.interval:PT5M}",
            initialDelayString = "${booklending.reconciliation.initial-delay:PT30S}")
    public void reconcile() {
        if (!properties.enabled()) {
            return;
        }
        run();
    }

    public int run() {
        Map<Long, Long> activeByBook = loans.countActiveGroupedByBook().stream()
                .collect(Collectors.toMap(ActiveLoanCount::bookId, ActiveLoanCount::activeLoans));

        int released = 0;
        for (BookClient.ReservationSnapshot snapshot : books.outstandingReservations()) {
            long expected = activeByBook.getOrDefault(snapshot.bookId(), 0L);
            long orphaned = snapshot.copiesOut() - expected;
            if (orphaned <= 0) {
                if (orphaned < 0) {
                    log.error("bookId={} has {} copies out but {} active loans; the catalog is under-reserved "
                            + "and needs a human", snapshot.bookId(), snapshot.copiesOut(), expected);
                }
                continue;
            }
            log.warn("bookId={} has {} copies out but only {} active loans; releasing {}",
                    snapshot.bookId(), snapshot.copiesOut(), expected, orphaned);
            for (int i = 0; i < orphaned; i++) {
                books.releaseCopy(snapshot.bookId());
                metrics.reservationReconciled();
                released++;
            }
        }
        if (released > 0) {
            log.info("Reconciliation returned {} orphaned copies to the shelf", released);
        }
        return released;
    }
}
