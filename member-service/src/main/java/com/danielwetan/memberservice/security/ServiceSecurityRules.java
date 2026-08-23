package com.danielwetan.memberservice.security;

import com.danielwetan.common.security.Roles;
import com.danielwetan.common.security.SecurityRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
class ServiceSecurityRules {

    @Bean
    SecurityRules memberServiceRules() {
        return auth -> auth
                .requestMatchers("/internal/**").hasRole(Roles.SERVICE)
                .requestMatchers(HttpMethod.GET, "/api/v1/members/me").authenticated()
                .requestMatchers("/api/v1/members/**").hasRole(Roles.LIBRARIAN);
    }
}
