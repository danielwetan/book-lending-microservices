package com.danielwetan.bookservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBookRequest(

        @NotBlank @Size(max = 500) String title,

        @NotBlank @Size(max = 300) String author,

        @NotBlank
        @Pattern(regexp = "^[0-9Xx\\- ]{10,17}$", message = "may only contain digits, X, spaces and hyphens")
        String isbn,

        @Min(1) @Max(10000) int totalCopies) {
}
