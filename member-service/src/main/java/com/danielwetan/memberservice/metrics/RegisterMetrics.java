package com.danielwetan.memberservice.metrics;

import com.danielwetan.common.observability.DomainCounters;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RegisterMetrics {

    private static final String REGISTERED = "booklending.members.registered";

    private final DomainCounters counters;

    @PostConstruct
    void registerCounters() {
        counters.register(REGISTERED, "Members added to the register");
    }

    public void memberRegistered() {
        counters.increment(REGISTERED);
    }
}
