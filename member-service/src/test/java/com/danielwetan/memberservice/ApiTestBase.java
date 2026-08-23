package com.danielwetan.memberservice;

import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;

@ActiveProfiles("test")
@Import(ApiTestBase.Containers.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class ApiTestBase {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    private DataSource dataSource;

    @TestConfiguration
    static class Containers {

        @Bean
        @ServiceConnection
        PostgreSQLContainer<?> postgresContainer() {
            return POSTGRES;
        }

    }

    @BeforeEach
    void resetDatabase() {
        new JdbcTemplate(dataSource).execute("truncate table members restart identity cascade");
    }

    protected TestRestTemplate asLibrarian() {
        return rest.withBasicAuth("librarian@example.com", "librarian-pw");
    }

    protected TestRestTemplate asAlice() {
        return rest.withBasicAuth("alice@example.com", "alice-pw");
    }

    protected TestRestTemplate asBob() {
        return rest.withBasicAuth("bob@example.com", "bob-pw");
    }

    protected TestRestTemplate asService() {
        return rest.withBasicAuth("member-service-api", "member-svc-secret");
    }
}
