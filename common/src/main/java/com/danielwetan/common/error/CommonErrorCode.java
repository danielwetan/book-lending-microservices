package com.danielwetan.common.error;

import lombok.Getter;

@Getter
public enum CommonErrorCode implements ErrorCode {

    VALIDATION_FAILED(ErrorType.INVALID, "Request failed validation"),
    MALFORMED_REQUEST(ErrorType.INVALID, "Request could not be read"),
    UNAUTHENTICATED(ErrorType.UNAUTHENTICATED, "Authentication required"),
    FORBIDDEN(ErrorType.FORBIDDEN, "Not allowed"),
    INTERNAL_ERROR(ErrorType.INTERNAL, "Unexpected error");

    private final ErrorType type;
    private final String message;

    CommonErrorCode(ErrorType type, String message) {
        this.type = type;
        this.message = message;
    }
}
