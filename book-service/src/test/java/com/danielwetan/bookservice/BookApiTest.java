package com.danielwetan.bookservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.dto.CreateBookRequest;
import com.danielwetan.bookservice.dto.UpdateBookRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

class BookApiTest extends ApiTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private BookResponse givenBook(String isbn, int copies) {
        return asLibrarian().postForEntity("/api/v1/books",
                new CreateBookRequest("Refactoring", "Martin Fowler", isbn, copies), BookResponse.class).getBody();
    }

    @Test
    void createsABookWithEveryCopyAvailable() {
        ResponseEntity<BookResponse> response = asLibrarian().postForEntity("/api/v1/books",
                new CreateBookRequest("Refactoring", "Martin Fowler", "978-0-13-475759-9", 3), BookResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).hasToString("/api/v1/books/1");
        assertThat(response.getBody().isbn()).isEqualTo("9780134757599");
        assertThat(response.getBody().availableCopies()).isEqualTo(3);
    }

    @Test
    void refusesAnIsbnThatIsTooLongForTheColumn() {
        ResponseEntity<ProblemDetail> response = asLibrarian().postForEntity("/api/v1/books",
                new CreateBookRequest("Refactoring", "Fowler", "12345678901234567", 1), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getProperties()).containsEntry("code", "VALIDATION_FAILED");
    }

    @Test
    void refusesCatalogWritesFromMembers() {
        ResponseEntity<ProblemDetail> response = asAlice().postForEntity("/api/v1/books",
                new CreateBookRequest("Refactoring", "Fowler", "9780134757599", 1), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void letsAnyAuthenticatedCallerBrowseTheCatalog() {
        assertThat(asAlice().getForEntity("/api/v1/books", Object.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rest.getForEntity("/api/v1/books", Object.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void keepsTheInternalApiForServiceAccountsOnly() {
        BookResponse book = givenBook("9780134757599", 1);

        assertThat(asLibrarian().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(asAlice().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(asService().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, BookResponse.class)
                .getBody().availableCopies()).isZero();
    }

    @Test
    void refusesToReserveWhenTheShelfIsEmpty() {
        BookResponse book = givenBook("9780134757599", 1);
        asService().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class);

        ResponseEntity<ProblemDetail> response = asService()
                .postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_NOT_AVAILABLE");
    }

    @Test
    void refusesToReleaseACopyThatWasNeverTaken() {
        BookResponse book = givenBook("9780134757599", 1);

        ResponseEntity<ProblemDetail> response = asService()
                .postForEntity("/internal/v1/books/" + book.id() + "/release", null, ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "NOTHING_TO_RELEASE");
    }

    @Test
    void answersNotFoundWhenReservingAnUnknownBook() {
        ResponseEntity<ProblemDetail> response = asService()
                .postForEntity("/internal/v1/books/9999/reserve", null, ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_NOT_FOUND");
    }

    @Test
    void refusesToShrinkTotalCopiesBelowTheCopiesOut() {
        BookResponse book = givenBook("9780134757599", 3);
        asService().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class);
        asService().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class);

        ResponseEntity<ProblemDetail> response = asLibrarian().exchange("/api/v1/books/" + book.id(), HttpMethod.PUT,
                new HttpEntity<>(new UpdateBookRequest("Refactoring", "Fowler", 1)), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "TOTAL_COPIES_BELOW_RESERVED");
    }

    @Test
    void refusesToDeleteABookWithCopiesOut() {
        BookResponse book = givenBook("9780134757599", 1);
        asService().postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class);

        ResponseEntity<ProblemDetail> response = asLibrarian()
                .exchange("/api/v1/books/" + book.id(), HttpMethod.DELETE, null, ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getProperties()).containsEntry("code", "BOOK_HAS_LOANS");
    }

    @Test
    void rejectsAnUnknownSortProperty() {
        ResponseEntity<ProblemDetail> response = asLibrarian()
                .getForEntity("/api/v1/books?sort=secret", ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getProperties()).containsEntry("code", "VALIDATION_FAILED");
    }

    @Test
    void onlyOneOfTwentySimultaneousReservationsGetsTheLastCopy() throws Exception {
        BookResponse book = givenBook("9780134757599", 1);
        int contenders = 20;
        CountDownLatch startLine = new CountDownLatch(1);
        List<HttpStatusCode> outcomes = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(contenders)) {
            List<Future<HttpStatusCode>> attempts = IntStream.range(0, contenders)
                    .mapToObj(i -> pool.submit(() -> {
                        startLine.await();
                        return asService()
                                .postForEntity("/internal/v1/books/" + book.id() + "/reserve", null, Object.class)
                                .getStatusCode();
                    }))
                    .toList();
            startLine.countDown();
            for (Future<HttpStatusCode> attempt : attempts) {
                outcomes.add(attempt.get(30, TimeUnit.SECONDS));
            }
        }

        assertThat(outcomes.stream().filter(HttpStatus.OK::equals).count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select available_copies from books where id = ?", Integer.class, book.id()))
                .isZero();
    }

    @Test
    void acceptsOnlyItsOwnServiceCredential() {
        assertThat(asService().getForEntity("/internal/v1/books/reservations", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(rest.withBasicAuth("member-service-api", "member-svc-secret")
                .getForEntity("/internal/v1/books/reservations", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(rest.withBasicAuth("loan-service-api", "loan-svc-secret")
                .getForEntity("/internal/v1/books/reservations", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
