package com.danielwetan.loanservice.client;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.LoanErrorCode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Component
public class MemberClient {

    private static final String SERVICE = "member-service";

    public record MemberView(Long id, String name, String email) {
    }

    private final RestClient client;

    public MemberClient(@Qualifier("memberServiceClient") RestClient client) {
        this.client = client;
    }

    @CircuitBreaker(name = SERVICE)
    @Retry(name = SERVICE, fallbackMethod = "unavailableById")
    public void requireExists(Long memberId) {
        get("/internal/v1/members/" + memberId, LoanErrorCode.MEMBER_NOT_FOUND);
    }

    @CircuitBreaker(name = SERVICE)
    @Retry(name = SERVICE, fallbackMethod = "unavailableByEmail")
    public MemberView findByEmail(String email) {
        return get(UriComponentsBuilder.fromPath("/internal/v1/members")
                .queryParam("email", email).toUriString(), LoanErrorCode.MEMBER_ACCOUNT_NOT_LINKED);
    }

    private MemberView get(String path, LoanErrorCode whenMissing) {
        ResponseEntity<MemberView> response;
        try {
            response = client.get().uri(path).retrieve().toEntity(MemberView.class);
        } catch (ResourceAccessException unreachable) {
            throw new UpstreamUnavailableException(SERVICE, unreachable.getMessage());
        }
        HttpStatusCode status = response.getStatusCode();
        if (status.is2xxSuccessful()) {
            return response.getBody();
        }
        if (status.value() == 403 || status.value() == 404) {
            throw new BusinessException(whenMissing);
        }
        throw new UpstreamUnavailableException(SERVICE, "status " + status);
    }

    @SuppressWarnings("unused")
    private void unavailableById(Long memberId, UpstreamUnavailableException failure) {
        log.warn("member-service unavailable for memberId={}: {}", memberId, failure.getMessage());
        throw new BusinessException(LoanErrorCode.MEMBER_SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unused")
    private void unavailableById(Long memberId, CallNotPermittedException breakerOpen) {
        log.warn("member-service breaker is open, failing fast for memberId={}", memberId);
        throw new BusinessException(LoanErrorCode.MEMBER_SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unused")
    private MemberView unavailableByEmail(String email, UpstreamUnavailableException failure) {
        log.warn("member-service unavailable resolving an account: {}", failure.getMessage());
        throw new BusinessException(LoanErrorCode.MEMBER_SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unused")
    private MemberView unavailableByEmail(String email, CallNotPermittedException breakerOpen) {
        log.warn("member-service breaker is open, failing fast");
        throw new BusinessException(LoanErrorCode.MEMBER_SERVICE_UNAVAILABLE);
    }
}
