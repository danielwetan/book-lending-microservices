package com.danielwetan.common.error;

import lombok.Getter;

@Getter
public enum LoanErrorCode implements ErrorCode {

    FORBIDDEN(ErrorType.FORBIDDEN, "Not allowed"),
    MEMBER_ACCOUNT_NOT_LINKED(ErrorType.FORBIDDEN, "No member record is linked to this account"),

    BOOK_NOT_FOUND(ErrorType.NOT_FOUND, "Book not found"),
    MEMBER_NOT_FOUND(ErrorType.NOT_FOUND, "Member not found"),
    LOAN_NOT_FOUND(ErrorType.NOT_FOUND, "Loan not found"),

    BOOK_NOT_AVAILABLE(ErrorType.CONFLICT, "No copies of this book are available"),
    LOAN_LIMIT_REACHED(ErrorType.CONFLICT, "Member has reached the maximum number of active loans"),
    MEMBER_HAS_OVERDUE_LOAN(ErrorType.CONFLICT, "Member has an overdue loan"),
    DUPLICATE_ACTIVE_LOAN(ErrorType.CONFLICT, "Member already has an active loan for this book"),
    LOAN_ALREADY_RETURNED(ErrorType.CONFLICT, "Loan has already been returned"),

    BOOK_SERVICE_UNAVAILABLE(ErrorType.UPSTREAM_UNAVAILABLE, "The catalog service is not reachable"),
    MEMBER_SERVICE_UNAVAILABLE(ErrorType.UPSTREAM_UNAVAILABLE, "The member service is not reachable")
;

    private final ErrorType type;
    private final String message;

    LoanErrorCode(ErrorType type, String message) {
        this.type = type;
        this.message = message;
    }
}
