package com.danielwetan.loanservice.dto;

import jakarta.validation.constraints.NotNull;

public record BorrowBookRequest(@NotNull Long bookId, @NotNull Long memberId) {
}
