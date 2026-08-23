package com.danielwetan.loanservice.metrics;

import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.common.observability.DomainCounters;
import jakarta.annotation.PostConstruct;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LendingMetrics {

    private static final String ISSUED = "booklending.loans.issued";
    private static final String RETURNED = "booklending.loans.returned";
    private static final String COMPENSATED = "booklending.loans.compensated";
    private static final String REJECTED = "booklending.loans.rejected";
    private static final String RECONCILED = "booklending.reservations.reconciled";

    private static final List<LoanErrorCode> RULE_REJECTIONS =
            List.of(LoanErrorCode.LOAN_LIMIT_REACHED, LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);

    private final DomainCounters counters;

    @PostConstruct
    void registerCounters() {
        counters.register(ISSUED, "Loans successfully issued");
        counters.register(RETURNED, "Loans successfully returned");
        counters.register(COMPENSATED, "Reservations handed back to book-service after a failed loan");
        counters.register(RECONCILED, "Orphaned reservations returned to the shelf by reconciliation");
        counters.register(REJECTED, "Borrow attempts rejected by a borrowing rule", "reason",
                RULE_REJECTIONS.stream().map(Enum::name).toList());
    }

    public void loanIssued() {
        counters.increment(ISSUED);
    }

    public void loanReturned() {
        counters.increment(RETURNED);
    }

    public void reservationCompensated() {
        counters.increment(COMPENSATED);
    }

    public void reservationReconciled() {
        counters.increment(RECONCILED);
    }

    public void borrowRejected(LoanErrorCode reason) {
        counters.increment(REJECTED, reason.name());
    }
}
