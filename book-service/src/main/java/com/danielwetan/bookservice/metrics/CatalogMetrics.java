package com.danielwetan.bookservice.metrics;

import com.danielwetan.common.observability.DomainCounters;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CatalogMetrics {

    private static final String ADDED = "booklending.books.added";
    private static final String RESERVED = "booklending.copies.reserved";
    private static final String RELEASED = "booklending.copies.released";

    private final DomainCounters counters;

    @PostConstruct
    void registerCounters() {
        counters.register(ADDED, "Books added to the catalog");
        counters.register(RESERVED, "Copies taken off the shelf");
        counters.register(RELEASED, "Copies put back on the shelf");
    }

    public void bookAdded() {
        counters.increment(ADDED);
    }

    public void copyReserved() {
        counters.increment(RESERVED);
    }

    public void copyReleased() {
        counters.increment(RELEASED);
    }
}
