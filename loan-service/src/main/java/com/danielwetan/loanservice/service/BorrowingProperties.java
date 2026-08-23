package com.danielwetan.loanservice.service;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "booklending.borrowing")
public record BorrowingProperties(

        @Min(1) @Max(100) int maxBooksPerMember,

        @Min(1) @Max(365) int maxLoanDurationDays,

        boolean allowBorrowIfOverdue) {
}
