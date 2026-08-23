package com.danielwetan.loanservice.service;

import com.danielwetan.loanservice.client.BookClient;
import com.danielwetan.loanservice.client.MemberClient;
import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.danielwetan.loanservice.entity.Loan;
import com.danielwetan.loanservice.repository.LoanRepository;
import com.danielwetan.loanservice.metrics.LendingMetrics;
import com.danielwetan.common.security.Roles;
import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.common.web.PageResponse;
import com.danielwetan.common.web.SortFields;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
class LoanServiceImpl implements LoanService {

    private static final Set<String> SORTABLE = Set.of("id", "borrowedAt", "dueDate", "returnedAt");

    private final LoanRepository loans;
    private final BookClient books;
    private final MemberClient members;
    private final BorrowingPolicy policy;
    private final LendingMetrics metrics;
    private final Clock clock;

    @Override
    @Transactional
    public LoanResponse borrow(BorrowBookRequest request, Authentication caller) {
        requireOwnership(request.memberId(), caller);
        members.requireExists(request.memberId());

        loans.lockMemberForBorrowing(request.memberId());

        LocalDate today = policy.today();
        long active = loans.countActiveByMember(request.memberId());
        boolean overdue = loans.existsOverdueByMember(request.memberId(), today);

        policy.rejectionFor(active, overdue).ifPresent(reason -> {
            metrics.borrowRejected(reason);
            log.warn("Borrow rejected memberId={} bookId={} reason={}", request.memberId(), request.bookId(), reason);
            throw new BusinessException(reason);
        });

        books.reserveCopy(request.bookId());

        Loan loan;
        try {
            loan = loans.saveAndFlush(Loan.builder()
                    .bookId(request.bookId())
                    .memberId(request.memberId())
                    .borrowedAt(Instant.now(clock))
                    .dueDate(policy.dueDateFor(today))
                    .build());
        } catch (DataIntegrityViolationException duplicate) {
            compensate(request.bookId());
            throw new BusinessException(LoanErrorCode.DUPLICATE_ACTIVE_LOAN);
        } catch (RuntimeException failure) {
            compensate(request.bookId());
            throw failure;
        }

        metrics.loanIssued();
        log.info("Loan issued id={} bookId={} memberId={} dueDate={}",
                loan.getId(), loan.getBookId(), loan.getMemberId(), loan.getDueDate());
        return LoanResponse.from(loan, today);
    }

    @Override
    @Transactional
    public LoanResponse returnLoan(Long loanId, Authentication caller) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new BusinessException(LoanErrorCode.LOAN_NOT_FOUND));
        requireOwnership(loan.getMemberId(), caller);

        loan.markReturned(Instant.now(clock));
        loans.flush();
        books.releaseCopy(loan.getBookId());

        metrics.loanReturned();
        log.info("Loan returned id={} bookId={} memberId={}", loan.getId(), loan.getBookId(), loan.getMemberId());
        return LoanResponse.from(loan, policy.today());
    }

    @Override
    @Transactional(readOnly = true)
    public LoanResponse getById(Long loanId, Authentication caller) {
        Loan loan = loans.findById(loanId).orElseThrow(() -> new BusinessException(LoanErrorCode.LOAN_NOT_FOUND));
        requireOwnership(loan.getMemberId(), caller);
        return LoanResponse.from(loan, policy.today());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LoanResponse> search(Long memberId, boolean activeOnly, Pageable pageable, Authentication caller) {
        Long scope = isLibrarian(caller) ? memberId : callerMemberId(caller);
        if (!isLibrarian(caller) && memberId != null && !memberId.equals(scope)) {
            throw new BusinessException(LoanErrorCode.FORBIDDEN);
        }
        LocalDate today = policy.today();
        boolean allMembers = scope == null;
        return PageResponse.from(
                loans.search(allMembers, allMembers ? -1L : scope, activeOnly, SortFields.check(pageable, SORTABLE)),
                loan -> LoanResponse.from(loan, today));
    }

    private void compensate(Long bookId) {
        try {
            books.releaseCopy(bookId);
        } catch (RuntimeException failure) {
            log.error("Compensation failed: bookId={} stays reserved until reconciliation picks it up",
                    bookId, failure);
        }
        metrics.reservationCompensated();
    }

    private void requireOwnership(Long memberId, Authentication caller) {
        if (isLibrarian(caller)) {
            return;
        }
        if (!memberId.equals(callerMemberId(caller))) {
            throw new BusinessException(LoanErrorCode.FORBIDDEN);
        }
    }

    private Long callerMemberId(Authentication caller) {
        return members.findByEmail(caller.getName()).id();
    }

    private boolean isLibrarian(Authentication caller) {
        return caller.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(Roles.LIBRARIAN_AUTHORITY));
    }
}
