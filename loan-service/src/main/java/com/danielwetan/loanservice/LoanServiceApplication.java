package com.danielwetan.loanservice;

import com.danielwetan.common.security.SecurityUsersProperties;
import com.danielwetan.loanservice.client.UpstreamProperties;
import com.danielwetan.loanservice.service.BorrowingProperties;
import com.danielwetan.loanservice.service.ReconciliationProperties;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication(scanBasePackages = {"com.danielwetan.loanservice", "com.danielwetan.common"})
@EnableConfigurationProperties({SecurityUsersProperties.class, BorrowingProperties.class, UpstreamProperties.class, ReconciliationProperties.class})
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
@OpenAPIDefinition(
        info = @Info(title = "Loan Service", version = "1.0.0"),
        security = @SecurityRequirement(name = "basicAuth"))
public class LoanServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoanServiceApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
