package com.danielwetan.common.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DomainCounters {

    private final MeterRegistry registry;
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    public void register(String name, String description) {
        counters.computeIfAbsent(name, key -> Counter.builder(key).description(description).register(registry));
    }

    public void register(String name, String description, String tagKey, Collection<String> tagValues) {
        tagValues.forEach(value -> counters.computeIfAbsent(name + "/" + value,
                key -> Counter.builder(name).description(description).tag(tagKey, value).register(registry)));
    }

    public void increment(String name) {
        Counter counter = counters.get(name);
        if (counter != null) {
            counter.increment();
        }
    }

    public void increment(String name, String tagValue) {
        Counter counter = counters.get(name + "/" + tagValue);
        if (counter != null) {
            counter.increment();
        }
    }
}
