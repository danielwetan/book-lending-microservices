package com.danielwetan.loanservice.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class BorrowingPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(BindBorrowingProperties.class);

    @Configuration
    @EnableConfigurationProperties(BorrowingProperties.class)
    static class BindBorrowingProperties {
    }

    private ApplicationContextRunner with(String maxBooks, String durationDays) {
        return runner.withPropertyValues(
                "booklending.borrowing.max-books-per-member=" + maxBooks,
                "booklending.borrowing.max-loan-duration-days=" + durationDays,
                "booklending.borrowing.allow-borrow-if-overdue=false");
    }

    @Test
    void bindsSaneConfiguration() {
        with("5", "14").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(BorrowingProperties.class).maxBooksPerMember()).isEqualTo(5);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "101"})
    void refusesToStartWithAnImpossibleLoanLimit(String maxBooks) {
        with(maxBooks, "14").run(context ->
                assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("maxBooksPerMember"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-7", "366"})
    void refusesToStartWithAnImpossibleLoanDuration(String durationDays) {
        with("5", durationDays).run(context ->
                assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("maxLoanDurationDays"));
    }

    @Test
    void refusesToStartWhenTheRulesAreMissingEntirely() {
        runner.run(context -> assertThat(context).hasFailed());
    }
}
