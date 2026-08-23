package com.danielwetan.loanservice.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "booklending.reconciliation")
public record ReconciliationProperties(boolean enabled) {
}
