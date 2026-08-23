package com.danielwetan.loanservice.client;

import com.danielwetan.common.observability.CorrelationIdFilter;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class UpstreamClientConfig {

    private static RestClient clientFor(UpstreamProperties.Upstream upstream, UpstreamProperties shared) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(shared.connectTimeout());
        factory.setReadTimeout(shared.readTimeout());
        return RestClient.builder()
                .baseUrl(upstream.url())
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, basic(upstream))
                .requestInterceptor((request, body, execution) -> {
                    String traceId = MDC.get(CorrelationIdFilter.MDC_KEY);
                    if (traceId != null) {
                        request.getHeaders().add(CorrelationIdFilter.HEADER, traceId);
                    }
                    return execution.execute(request, body);
                })
                .defaultStatusHandler(status -> status.isError(), (request, response) -> {
                })
                .build();
    }

    private static String basic(UpstreamProperties.Upstream upstream) {
        String raw = upstream.username() + ":" + upstream.password();
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Bean
    RestClient bookServiceClient(UpstreamProperties properties) {
        return clientFor(properties.book(), properties);
    }

    @Bean
    RestClient memberServiceClient(UpstreamProperties properties) {
        return clientFor(properties.member(), properties);
    }
}
