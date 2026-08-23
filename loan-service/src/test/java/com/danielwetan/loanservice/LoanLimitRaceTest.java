package com.danielwetan.loanservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.UpstreamStubs;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.JdbcTemplate;

class LoanLimitRaceTest extends ApiTestBase {

    private static final int ATTEMPTS = 8;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void neverLetsAMemberExceedTheActiveLoanLimit() throws Exception {
        UpstreamStubs.memberExists(1L, "alice@example.com");
        IntStream.range(0, ATTEMPTS).forEach(i -> UpstreamStubs.bookIsAvailable(100L + i));

        CountDownLatch startLine = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(ATTEMPTS)) {
            List<Future<HttpStatusCode>> attempts = IntStream.range(0, ATTEMPTS)
                    .mapToObj(i -> pool.submit(() -> {
                        startLine.await();
                        return asAlice().postForEntity("/api/v1/loans",
                                new BorrowBookRequest(100L + i, 1L), Object.class).getStatusCode();
                    }))
                    .toList();
            startLine.countDown();
            for (Future<HttpStatusCode> attempt : attempts) {
                attempt.get(30, TimeUnit.SECONDS);
            }
        }

        assertThat(jdbc.queryForObject(
                "select count(*) from loans where member_id = 1 and returned_at is null", Long.class))
                .as("the test profile allows two active loans")
                .isLessThanOrEqualTo(2L);
    }
}
