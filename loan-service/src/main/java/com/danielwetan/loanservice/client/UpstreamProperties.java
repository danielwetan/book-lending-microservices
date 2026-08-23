package com.danielwetan.loanservice.client;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "booklending.upstream")
public record UpstreamProperties(

        @NotNull @Valid Upstream book,

        @NotNull @Valid Upstream member,

        @NotNull Duration connectTimeout,

        @NotNull Duration readTimeout) {

    public record Upstream(@NotBlank String url, @NotBlank String username, @NotBlank String password) {
    }
}
