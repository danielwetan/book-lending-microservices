package com.danielwetan.loanservice.client;

import lombok.Getter;

@Getter
public class UpstreamUnavailableException extends RuntimeException {

    private final String service;

    public UpstreamUnavailableException(String service, String detail) {
        super(service + " is not answering: " + detail);
        this.service = service;
    }
}
