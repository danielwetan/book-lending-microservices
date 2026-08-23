package com.danielwetan.loanservice.dto;

import com.danielwetan.loanservice.entity.Loan;
import java.time.Instant;
import java.time.LocalDate;

public record LoanResponse(Long id,
                           Long bookId,
                           Long memberId,
                           Instant borrowedAt,
                           LocalDate dueDate,
                           Instant returnedAt,
                           boolean overdue) {

    public static LoanResponse from(Loan loan, LocalDate today) {
        return new LoanResponse(loan.getId(),
                loan.getBookId(),
                loan.getMemberId(),
                loan.getBorrowedAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.isOverdueOn(today));
    }
}
