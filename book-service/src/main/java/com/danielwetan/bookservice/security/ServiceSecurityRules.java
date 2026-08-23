package com.danielwetan.bookservice.security;

import com.danielwetan.common.security.Roles;
import com.danielwetan.common.security.SecurityRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
class ServiceSecurityRules {

    @Bean
    SecurityRules bookServiceRules() {
        return auth -> auth
                .requestMatchers("/internal/**").hasRole(Roles.SERVICE)
                .requestMatchers(HttpMethod.GET, "/api/v1/books/**").authenticated()
                .requestMatchers("/api/v1/books/**").hasRole(Roles.LIBRARIAN);
    }
}
