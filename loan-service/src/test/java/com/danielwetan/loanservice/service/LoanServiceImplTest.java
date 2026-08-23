package com.danielwetan.loanservice.service;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.loanservice.client.BookClient;
import com.danielwetan.loanservice.client.MemberClient;
import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.danielwetan.loanservice.entity.Loan;
import com.danielwetan.loanservice.metrics.LendingMetrics;
import com.danielwetan.loanservice.repository.LoanRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class LoanServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);

    @Mock
    private LoanRepository loans;

    @Mock
    private BookClient books;

    @Mock
    private MemberClient members;

    @Mock
    private LendingMetrics metrics;

    private LoanServiceImpl service;

    private static Authentication member(String email) {
        return new UsernamePasswordAuthenticationToken(email, "n/a", List.of(new SimpleGrantedAuthority("ROLE_MEMBER")));
    }

    private static Authentication librarian() {
        return new UsernamePasswordAuthenticationToken("librarian@example.com", "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_LIBRARIAN")));
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new LoanServiceImpl(loans, books, members,
                new BorrowingPolicy(new BorrowingProperties(2, 14, false), clock), metrics, clock);
    }

    private void aliceIsMemberOne() {
        when(members.findByEmail("alice@example.com"))
                .thenReturn(new MemberClient.MemberView(1L, "Alice", "alice@example.com"));
    }

    @Test
    void reservesACopyAndStampsTheDueDateFromConfiguration() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(0L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(false);
        when(loans.saveAndFlush(any(Loan.class))).thenAnswer(call -> call.getArgument(0));

        LoanResponse loan = service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com"));

        verify(members).requireExists(1L);
        verify(loans).lockMemberForBorrowing(1L);
        verify(books).reserveCopy(9L);
        verify(metrics).loanIssued();
        assertThat(loan.dueDate()).isEqualTo(LocalDate.of(2026, 3, 15));
        assertThat(loan.borrowedAt()).isEqualTo(NOW);
    }

    @Test
    void locksTheMemberBeforeItCountsTheirLoans() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(2L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(false);

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.LOAN_LIMIT_REACHED);

        verify(loans).lockMemberForBorrowing(1L);
        verify(books, never()).reserveCopy(anyLong());
        verify(metrics).borrowRejected(LoanErrorCode.LOAN_LIMIT_REACHED);
    }

    @Test
    void neverReservesACopyForAnOverdueMember() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(0L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(true);

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);

        verify(books, never()).reserveCopy(anyLong());
        verify(metrics).borrowRejected(LoanErrorCode.MEMBER_HAS_OVERDUE_LOAN);
    }

    @Test
    void handsTheCopyBackWhenTheLoanRowCannotBeWritten() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(0L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(false);
        when(loans.saveAndFlush(any(Loan.class)))
                .thenThrow(new DataIntegrityViolationException("uq_loans_active_member_book"));

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.DUPLICATE_ACTIVE_LOAN);

        verify(books).reserveCopy(9L);
        verify(books).releaseCopy(9L);
        verify(metrics).reservationCompensated();
        verify(metrics, never()).loanIssued();
    }

    @Test
    void compensatesWhenAnythingAfterTheReservationBlowsUp() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(0L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(false);
        when(loans.saveAndFlush(any(Loan.class))).thenThrow(new IllegalStateException("connection reset"));

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com")))
                .isInstanceOf(IllegalStateException.class);

        verify(books).releaseCopy(9L);
        verify(metrics).reservationCompensated();
    }

    @Test
    void stopsAMemberBorrowingForSomeoneElseBeforeAnyUpstreamCall() {
        aliceIsMemberOne();

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 2L), member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.FORBIDDEN);

        verify(members, never()).requireExists(anyLong());
        verify(books, never()).reserveCopy(anyLong());
    }

    @Test
    void lettingTheCatalogFailStopsTheLoanBeingWritten() {
        aliceIsMemberOne();
        when(loans.countActiveByMember(1L)).thenReturn(0L);
        when(loans.existsOverdueByMember(1L, TODAY)).thenReturn(false);
        doThrow(new BusinessException(LoanErrorCode.BOOK_NOT_AVAILABLE)).when(books).reserveCopy(9L);

        assertThatThrownBy(() -> service.borrow(new BorrowBookRequest(9L, 1L), member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.BOOK_NOT_AVAILABLE);

        verify(loans, never()).saveAndFlush(any());
        verify(books, never()).releaseCopy(anyLong());
    }

    @Test
    void returnsTheCopyAfterTheLoanIsStamped() {
        aliceIsMemberOne();
        Loan loan = Loan.builder().bookId(9L).memberId(1L).borrowedAt(NOW).dueDate(TODAY.plusDays(14)).build();
        when(loans.findByIdForUpdate(4L)).thenReturn(Optional.of(loan));

        LoanResponse returned = service.returnLoan(4L, member("alice@example.com"));

        verify(books).releaseCopy(9L);
        verify(metrics).loanReturned();
        assertThat(returned.returnedAt()).isEqualTo(NOW);
    }

    @Test
    void refusesToReturnALoanTwiceAndLeavesTheCatalogAlone() {
        aliceIsMemberOne();
        Loan loan = Loan.builder().bookId(9L).memberId(1L).borrowedAt(NOW)
                .dueDate(TODAY.plusDays(14)).returnedAt(NOW).build();
        when(loans.findByIdForUpdate(4L)).thenReturn(Optional.of(loan));

        assertThatThrownBy(() -> service.returnLoan(4L, member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.LOAN_ALREADY_RETURNED);

        verify(books, never()).releaseCopy(anyLong());
    }

    @Test
    void refusesToReturnSomeoneElsesLoan() {
        aliceIsMemberOne();
        when(loans.findByIdForUpdate(4L)).thenReturn(Optional.of(
                Loan.builder().bookId(9L).memberId(2L).borrowedAt(NOW).dueDate(TODAY.plusDays(14)).build()));

        assertThatThrownBy(() -> service.returnLoan(4L, member("alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(LoanErrorCode.FORBIDDEN);
    }

    @Test
    void narrowsAMembersListingToTheirOwnLoans() {
        aliceIsMemberOne();
        when(loans.search(any(Boolean.class), anyLong(), any(Boolean.class), any()))
                .thenReturn(Page.empty());

        service.search(null, false, PageRequest.of(0, 10), member("alice@example.com"));

        verify(loans).search(ArgumentMatchers.eq(false), ArgumentMatchers.eq(1L),
                any(Boolean.class), any());
    }

    @Test
    void opensTheListingToEveryMemberForALibrarian() {
        when(loans.search(any(Boolean.class), anyLong(), any(Boolean.class), any()))
                .thenReturn(Page.empty());

        service.search(null, false, PageRequest.of(0, 10), librarian());

        verify(loans).search(ArgumentMatchers.eq(true), anyLong(), any(Boolean.class), any());
    }
}
