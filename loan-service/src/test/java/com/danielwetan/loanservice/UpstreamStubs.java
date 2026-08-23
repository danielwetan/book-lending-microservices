package com.danielwetan.loanservice;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.http.Fault;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;


public final class UpstreamStubs {

    public static final WireMockServer BOOK_SERVICE = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    public static final WireMockServer MEMBER_SERVICE = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        BOOK_SERVICE.start();
        MEMBER_SERVICE.start();
    }

    private UpstreamStubs() {
    }

    public static void reset() {
        BOOK_SERVICE.resetAll();
        MEMBER_SERVICE.resetAll();
    }

    public static void bookIsAvailable(long bookId) {
        BOOK_SERVICE.stubFor(post(urlPathEqualTo("/internal/v1/books/" + bookId + "/reserve"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":" + bookId + ",\"availableCopies\":1}")));
        BOOK_SERVICE.stubFor(post(urlPathEqualTo("/internal/v1/books/" + bookId + "/release"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":" + bookId + ",\"availableCopies\":2}")));
    }

    public static void bookHasNoCopies(long bookId) {
        BOOK_SERVICE.stubFor(post(urlPathEqualTo("/internal/v1/books/" + bookId + "/reserve"))
                .willReturn(aResponse().withStatus(409).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"code\":\"BOOK_NOT_AVAILABLE\"}")));
    }

    public static void bookDoesNotExist(long bookId) {
        BOOK_SERVICE.stubFor(post(urlPathMatching("/internal/v1/books/" + bookId + "/(reserve|release)"))
                .willReturn(aResponse().withStatus(404).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"code\":\"BOOK_NOT_FOUND\"}")));
    }

    public static void bookServiceIsDown(long bookId) {
        BOOK_SERVICE.stubFor(post(urlPathMatching("/internal/v1/books/" + bookId + "/(reserve|release)"))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    public static void bookServiceErrors(long bookId) {
        BOOK_SERVICE.stubFor(post(urlPathMatching("/internal/v1/books/" + bookId + "/(reserve|release)"))
                .willReturn(aResponse().withStatus(503)));
    }

    public static void reservationsAre(String json) {
        BOOK_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/books/reservations"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(json)));
    }

    public static void reservationsAreUnavailable() {
        BOOK_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/books/reservations"))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    public static void memberExists(long memberId, String email) {
        MEMBER_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/members/" + memberId))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":" + memberId + ",\"name\":\"Test\",\"email\":\"" + email + "\"}")));
        MEMBER_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/members"))
                .withQueryParam("email", WireMock.equalTo(email))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":" + memberId + ",\"name\":\"Test\",\"email\":\"" + email + "\"}")));
    }

    public static void memberDoesNotExist(long memberId) {
        MEMBER_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/members/" + memberId))
                .willReturn(aResponse().withStatus(404).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"code\":\"MEMBER_NOT_FOUND\"}")));
    }

    public static void accountIsNotLinked(String email) {
        MEMBER_SERVICE.stubFor(get(urlPathEqualTo("/internal/v1/members"))
                .withQueryParam("email", WireMock.equalTo(email))
                .willReturn(aResponse().withStatus(403).withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"code\":\"MEMBER_ACCOUNT_NOT_LINKED\"}")));
    }
}
