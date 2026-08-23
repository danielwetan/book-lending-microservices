package com.danielwetan.common.error;

import lombok.Getter;

@Getter
public enum MemberErrorCode implements ErrorCode {

    MEMBER_ACCOUNT_NOT_LINKED(ErrorType.FORBIDDEN, "No member record is linked to this account"),

    MEMBER_NOT_FOUND(ErrorType.NOT_FOUND, "Member not found"),

    EMAIL_ALREADY_EXISTS(ErrorType.CONFLICT, "A member with this email already exists")
;

    private final ErrorType type;
    private final String message;

    MemberErrorCode(ErrorType type, String message) {
        this.type = type;
        this.message = message;
    }
}
