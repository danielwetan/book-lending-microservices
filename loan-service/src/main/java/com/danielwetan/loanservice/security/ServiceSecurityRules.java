package com.danielwetan.loanservice.security;

import com.danielwetan.common.security.Roles;
import com.danielwetan.common.security.SecurityRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
class ServiceSecurityRules {

    @Bean
    SecurityRules loanServiceRules() {
        return auth -> auth
                .requestMatchers("/internal/**").hasRole(Roles.SERVICE)
                .requestMatchers("/api/v1/loans/**").authenticated();
    }
}
