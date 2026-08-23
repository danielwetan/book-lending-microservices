# Book Lending Platform

Three Spring Boot services for borrowing and returning library books. Each owns its own PostgreSQL database
and calls the others over HTTP with Basic authentication.

Java 21, Spring Boot 3.5, PostgreSQL 16, Flyway, Docker Compose.

## Structure

```
common/           shared jar: error contract, paging, security chain, metrics helper
book-service/     catalog and copy availability    port 8081, booksdb
member-service/   member register                  port 8082, membersdb
loan-service/     loans and borrowing rules        port 8083, loansdb
docker-compose.yml
scripts/resilience-test.sh
```

Every service package is laid out the same way:

```
com/danielwetan/<service_name>/
  controller/
  service/
  repository/
  entity/
  dto/
  security/
```

## Run

Docker is all you need to start the platform.

```
cp .env.example .env
docker compose up --build
```

Health checks:

```
curl localhost:8081/actuator/health
curl localhost:8082/actuator/health
curl localhost:8083/actuator/health
```

## Configuration

Copy `.env.example` to `.env` and change the passwords. Defaults are for local use only.

| Variable | Default | Purpose |
| --- | --- | --- |
| `BOOKS_DB_PASSWORD` | `books` | password for the `booksdb` database |
| `MEMBERS_DB_PASSWORD` | `members` | password for the `membersdb` database |
| `LOANS_DB_PASSWORD` | `loans` | password for the `loansdb` database |
| `BOOK_SERVICE_API_PASSWORD` | `book-svc-secret` | password loan-service uses to call book-service |
| `MEMBER_SERVICE_API_PASSWORD` | `member-svc-secret` | password loan-service uses to call member-service |
| `BOOKLENDING_MAX_BOOKS_PER_MEMBER` | `5` | how many active loans one member may hold |
| `BOOKLENDING_MAX_LOAN_DURATION_DAYS` | `14` | days added to the borrow date to get the due date |
| `BOOKLENDING_ALLOW_BORROW_IF_OVERDUE` | `false` | whether a member with an overdue loan may borrow again |
| `BOOKLENDING_RECONCILIATION_INTERVAL` | `PT5M` | how often reserved copies with no active loan are released |
| `BOOKLENDING_RECONCILIATION_INITIAL_DELAY` | `PT30S` | delay before the first reconciliation run |
| `BREAKER_OPEN_WAIT` | `10s` | how long the circuit breaker stays open before retrying an upstream service |
| `FLYWAY_LOCATIONS` | `classpath:db/migration,classpath:db/seed` | drop the seed entry to start with empty databases |

## Users

Demo credentials, defined as bcrypt hashes in each service's `application.yml`.

| Username | Password | Role |
| --- | --- | --- |
| `librarian@example.com` | `librarian-pw` | LIBRARIAN, manages catalog and register, sees all loans |
| `alice@example.com` | `alice-pw` | MEMBER, borrows and returns, sees own loans |
| `bob@example.com` | `bob-pw` | MEMBER |

Each service also has its own account for its internal API, so a leaked credential only opens one service.
Other approaches would work, but this one is simple enough for a demo.

## Swagger UI
Click Authorize in Swagger UI and enter one of the demo accounts. Use the librarian account for management tasks, or Alice/Bob’s account to test member features.

| Service | URL |
| --- | --- |
| book-service | http://localhost:8081/swagger-ui.html |
| member-service | http://localhost:8082/swagger-ui.html |
| loan-service | http://localhost:8083/swagger-ui.html |

## Errors

Errors are RFC 7807 problem documents with a stable `code` and a `traceId` matching the `X-Request-Id`
header:

```json
{"status":409,"detail":"No copies of this book are available","code":"BOOK_NOT_AVAILABLE","traceId":"da96..."}
```

## Tests

Build the shared library first, then each service.

```
cd common && ./mvnw install -DskipTests && cd ..
cd book-service && ./mvnw verify && cd ..
cd member-service && ./mvnw verify && cd ..
cd loan-service && ./mvnw verify && cd ..
```

Docker must be running, and `JAVA_HOME` must point at a JDK 21 or newer, because the Maven wrapper needs it.
Integration tests start their own PostgreSQL through Testcontainers.

Tests mirror the main source layout: `service/` for unit tests with Mockito, `controller/` for `@WebMvcTest`
slices, `repository/` against real SQL, `client/` for retry and circuit breaker behaviour with WireMock.

## Consistency across services

Borrowing cannot be one transaction because there are three databases. loan-service reserves a copy in
book-service, then writes the loan. If the write fails it releases the copy again. If that release also
fails, the copy stays reserved with no loan behind it.

A scheduled job in loan-service fixes that. It asks book-service which books have copies out, compares
against its own active loan counts, and releases the difference. It runs every five minutes, and you can
trigger it by hand:

```
curl -s -u loan-service-api:loan-svc-secret -X POST localhost:8083/internal/v1/reconciliation
```

loan-service retries a failed call up to three times for connection problems and server errors, but never
for a `404` or a `409`. Once half the calls in a ten call window have failed, the circuit breaker opens and
stops calling that service until `BREAKER_OPEN_WAIT` has passed.

## Observability

`/actuator/health` is open. Metrics, Prometheus and circuit breaker endpoints require LIBRARIAN. Readiness
includes the database check, so an orchestrator stops routing traffic to an instance that has lost its
database. Liveness does not.

Every request gets an `X-Request-Id`, forwarded on calls to other services, so one ID follows a borrow
through all three. Logs are ECS JSON. Request bodies, passwords and emails are never logged.

Counters: `booklending.books.added`, `booklending.copies.reserved`, `booklending.copies.released`,
`booklending.members.registered`, `booklending.loans.issued`, `booklending.loans.returned`,
`booklending.loans.rejected{reason}`, `booklending.loans.compensated`,
`booklending.reservations.reconciled`.
