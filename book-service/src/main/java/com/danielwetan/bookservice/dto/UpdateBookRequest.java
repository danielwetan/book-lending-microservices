package com.danielwetan.bookservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateBookRequest(

        @NotBlank @Size(max = 500) String title,

        @NotBlank @Size(max = 300) String author,

        @Min(1) @Max(10000) int totalCopies) {
}
