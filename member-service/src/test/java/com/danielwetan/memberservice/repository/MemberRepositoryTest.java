package com.danielwetan.memberservice.repository;

import com.danielwetan.memberservice.ApiTestBase;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.danielwetan.memberservice.entity.Member;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class MemberRepositoryTest extends ApiTestBase {

    @Autowired
    private MemberRepository members;

    @Test
    void findsAMemberWhateverCaseTheEmailIsGivenIn() {
        members.saveAndFlush(Member.builder().name("Alice").email("alice@example.com").build());

        assertThat(members.findByEmailIgnoreCase("ALICE@EXAMPLE.COM")).isPresent();
        assertThat(members.existsByEmailIgnoreCase("Alice@Example.Com")).isTrue();
    }

    @Test
    void rejectsTwoMembersWhoseEmailsDifferOnlyByCase() {
        members.saveAndFlush(Member.builder().name("Alice").email("alice@example.com").build());

        assertThatThrownBy(() -> members.saveAndFlush(
                Member.builder().name("Alice Again").email("ALICE@example.com").build()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_members_email_lower");
    }

    @Test
    void reportsNoMatchForAnUnknownAddress() {
        assertThat(members.findByEmailIgnoreCase("nobody@example.com")).isEmpty();
    }
}
