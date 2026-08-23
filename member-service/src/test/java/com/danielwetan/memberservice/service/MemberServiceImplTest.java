package com.danielwetan.memberservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.MemberErrorCode;
import com.danielwetan.memberservice.dto.CreateMemberRequest;
import com.danielwetan.memberservice.entity.Member;
import com.danielwetan.memberservice.metrics.RegisterMetrics;
import com.danielwetan.memberservice.repository.MemberRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberServiceImplTest {

    @Mock
    private MemberRepository members;

    @Mock
    private RegisterMetrics metrics;

    @InjectMocks
    private MemberServiceImpl service;

    @Test
    void storesEmailsLowercasedAndTrimmed() {
        when(members.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(members.save(any(Member.class))).thenAnswer(call -> call.getArgument(0));

        service.create(new CreateMemberRequest("  Alice Wong  ", "  Alice@Example.COM  "));

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(members).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("alice@example.com");
        assertThat(saved.getValue().getName()).isEqualTo("Alice Wong");
        verify(metrics).memberRegistered();
    }

    @Test
    void refusesADuplicateEmailWithoutHittingSave() {
        when(members.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateMemberRequest("Alice", "alice@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(MemberErrorCode.EMAIL_ALREADY_EXISTS);
        verify(members, never()).save(any());
    }

    @Test
    void reportsAMissingMember() {
        when(members.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    void tellsAnUnlinkedAccountApartFromAMissingMember() {
        when(members.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getByEmail("ghost@example.com"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(MemberErrorCode.MEMBER_ACCOUNT_NOT_LINKED);
    }

    @Test
    void resolvesAMemberWhateverCaseTheLoginUses() {
        when(members.findByEmailIgnoreCase("Alice@Example.com"))
                .thenReturn(Optional.of(Member.builder().name("Alice").email("alice@example.com").build()));

        assertThat(service.getByEmail("Alice@Example.com").email()).isEqualTo("alice@example.com");
    }
}
