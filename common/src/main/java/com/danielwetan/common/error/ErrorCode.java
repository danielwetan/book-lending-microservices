package com.danielwetan.common.error;

public interface ErrorCode {

    String name();

    ErrorType getType();

    String getMessage();
}
