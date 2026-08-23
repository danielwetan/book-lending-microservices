package com.danielwetan.memberservice;

import static org.assertj.core.api.Assertions.assertThat;

import com.danielwetan.memberservice.dto.CreateMemberRequest;
import com.danielwetan.memberservice.dto.MemberResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

class MemberApiTest extends ApiTestBase {

    private MemberResponse givenMember(String name, String email) {
        return asLibrarian().postForEntity("/api/v1/members",
                new CreateMemberRequest(name, email), MemberResponse.class).getBody();
    }

    @Test
    void registersAMemberWithANormalisedEmail() {
        ResponseEntity<MemberResponse> response = asLibrarian().postForEntity("/api/v1/members",
                new CreateMemberRequest("  Alice Wong ", "Alice@Example.COM"), MemberResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().name()).isEqualTo("Alice Wong");
        assertThat(response.getBody().email()).isEqualTo("alice@example.com");
    }

    @Test
    void treatsEmailsDifferingOnlyByCaseAsDuplicates() {
        givenMember("Alice", "alice@example.com");

        ResponseEntity<ProblemDetail> duplicate = asLibrarian().postForEntity("/api/v1/members",
                new CreateMemberRequest("Alice Again", "ALICE@EXAMPLE.COM"), ProblemDetail.class);

        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody().getProperties()).containsEntry("code", "EMAIL_ALREADY_EXISTS");
    }

    @Test
    void rejectsAnAddressThatIsNotAnEmail() {
        ResponseEntity<ProblemDetail> response = asLibrarian().postForEntity("/api/v1/members",
                new CreateMemberRequest("Alice", "not-an-email"), ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getProperties()).containsEntry("code", "VALIDATION_FAILED");
    }

    @Test
    void keepsTheRegisterToLibrarians() {
        MemberResponse bob = givenMember("Bob", "bob@example.com");

        assertThat(asAlice().getForEntity("/api/v1/members", ProblemDetail.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(asAlice().getForEntity("/api/v1/members/" + bob.id(), ProblemDetail.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(asLibrarian().getForEntity("/api/v1/members", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void letsAMemberSeeOnlyTheirOwnRecord() {
        MemberResponse alice = givenMember("Alice", "alice@example.com");

        ResponseEntity<MemberResponse> response = asAlice().getForEntity("/api/v1/members/me", MemberResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().id()).isEqualTo(alice.id());
    }

    @Test
    void tellsAnUnlinkedAccountApart() {
        ResponseEntity<ProblemDetail> response = asBob().getForEntity("/api/v1/members/me", ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getProperties()).containsEntry("code", "MEMBER_ACCOUNT_NOT_LINKED");
    }

    @Test
    void keepsTheLookupApiForServiceAccountsOnly() {
        MemberResponse alice = givenMember("Alice", "alice@example.com");

        assertThat(asLibrarian().getForEntity("/internal/v1/members/" + alice.id(), Object.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(asService().getForEntity("/internal/v1/members/" + alice.id(), MemberResponse.class).getBody().id())
                .isEqualTo(alice.id());
        assertThat(asService().getForEntity("/internal/v1/members?email=alice@example.com", MemberResponse.class)
                .getBody().email()).isEqualTo("alice@example.com");
    }

    @Test
    void answersNotFoundForAnUnknownMemberOnTheLookupApi() {
        ResponseEntity<ProblemDetail> response = asService()
                .getForEntity("/internal/v1/members/9999", ProblemDetail.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getProperties()).containsEntry("code", "MEMBER_NOT_FOUND");
    }

    @Test
    void rejectsAnonymousCallers() {
        assertThat(rest.getForEntity("/api/v1/members/me", ProblemDetail.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void acceptsOnlyItsOwnServiceCredential() {
        givenMember("Alice", "alice@example.com");

        assertThat(asService().getForEntity("/internal/v1/members/1", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(rest.withBasicAuth("book-service-api", "book-svc-secret")
                .getForEntity("/internal/v1/members/1", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(rest.withBasicAuth("loan-service-api", "loan-svc-secret")
                .getForEntity("/internal/v1/members/1", Object.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
