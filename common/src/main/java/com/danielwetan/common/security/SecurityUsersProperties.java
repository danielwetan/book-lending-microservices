package com.danielwetan.common.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "booklending.security")
public record SecurityUsersProperties(@NotEmpty @Valid List<User> users) {

    public record User(@NotBlank String username, @NotBlank String password, @NotBlank String role) {
    }
}
