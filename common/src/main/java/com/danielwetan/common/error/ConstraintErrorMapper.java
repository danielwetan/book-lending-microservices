package com.danielwetan.common.error;

import java.util.Optional;

@FunctionalInterface
public interface ConstraintErrorMapper {

    Optional<ErrorCode> map(String constraintMessage);
}
