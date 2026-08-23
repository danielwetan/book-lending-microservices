package com.danielwetan.common.error;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class DomainConstraintErrors implements ConstraintErrorMapper {

    private static final Map<String, ErrorCode> BY_CONSTRAINT = Map.of(
            "uq_books_isbn", BookErrorCode.ISBN_ALREADY_EXISTS,
            "ck_books_available_not_negative", BookErrorCode.BOOK_NOT_AVAILABLE,
            "ck_books_available_within_total", BookErrorCode.NOTHING_TO_RELEASE,
            "uq_members_email_lower", MemberErrorCode.EMAIL_ALREADY_EXISTS,
            "uq_loans_active_member_book", LoanErrorCode.DUPLICATE_ACTIVE_LOAN);

    @Override
    public Optional<ErrorCode> map(String constraintMessage) {
        String cause = constraintMessage.toLowerCase(Locale.ROOT);
        return BY_CONSTRAINT.entrySet().stream()
                .filter(entry -> cause.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst();
    }
}
