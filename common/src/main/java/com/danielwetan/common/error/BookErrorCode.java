package com.danielwetan.common.error;

import lombok.Getter;

@Getter
public enum BookErrorCode implements ErrorCode {

    BOOK_NOT_FOUND(ErrorType.NOT_FOUND, "Book not found"),

    ISBN_ALREADY_EXISTS(ErrorType.CONFLICT, "A book with this ISBN already exists"),
    BOOK_NOT_AVAILABLE(ErrorType.CONFLICT, "No copies of this book are available"),
    NOTHING_TO_RELEASE(ErrorType.CONFLICT, "Every copy of this book is already on the shelf"),
    TOTAL_COPIES_BELOW_RESERVED(ErrorType.CONFLICT, "Total copies cannot be fewer than the copies currently out"),
    BOOK_HAS_LOANS(ErrorType.CONFLICT, "Book has copies out on loan and cannot be deleted")
;

    private final ErrorType type;
    private final String message;

    BookErrorCode(ErrorType type, String message) {
        this.type = type;
        this.message = message;
    }
}
