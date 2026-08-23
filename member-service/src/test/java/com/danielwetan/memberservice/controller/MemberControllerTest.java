package com.danielwetan.memberservice.controller;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.GlobalExceptionHandler;
import com.danielwetan.common.error.MemberErrorCode;
import com.danielwetan.common.web.PageResponse;
import com.danielwetan.memberservice.SliceSecurity;
import com.danielwetan.memberservice.dto.MemberResponse;
import com.danielwetan.memberservice.service.MemberService;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ActiveProfiles("test")
@WebMvcTest(MemberController.class)
@Import({SliceSecurity.class, GlobalExceptionHandler.class})
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberService members;

    private static final MemberResponse ALICE = new MemberResponse(1L, "Alice Wong", "alice@example.com");

    @Test
    void answersCreatedWithALocationHeader() throws Exception {
        when(members.create(any())).thenReturn(ALICE);

        mockMvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice Wong","email":"alice@example.com"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/members/1"));
    }

    @Test
    void rejectsAnAddressThatIsNotAnEmail() throws Exception {
        mockMvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice","email":"not-an-email"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("email")));
    }

    @Test
    void rejectsAMissingName() throws Exception {
        mockMvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void surfacesADuplicateEmailAsAConflict() throws Exception {
        when(members.create(any())).thenThrow(new BusinessException(MemberErrorCode.EMAIL_ALREADY_EXISTS));

        mockMvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice","email":"alice@example.com"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void turnsAMissingMemberIntoNotFound() throws Exception {
        when(members.getById(9L)).thenThrow(new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));

        mockMvc.perform(get("/api/v1/members/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
    }

    @Test
    void answersTheCallersOwnRecordOnMe() throws Exception {
        when(members.getByEmail("alice@example.com")).thenReturn(ALICE);

        mockMvc.perform(get("/api/v1/members/me")
                        .with(SecurityMockMvcRequestPostProcessors.user("alice@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void reportsAnAccountWithNoMemberRecord() throws Exception {
        when(members.getByEmail("ghost@example.com"))
                .thenThrow(new BusinessException(MemberErrorCode.MEMBER_ACCOUNT_NOT_LINKED));

        mockMvc.perform(get("/api/v1/members/me")
                        .with(SecurityMockMvcRequestPostProcessors.user("ghost@example.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEMBER_ACCOUNT_NOT_LINKED"));
    }

    @Test
    void returnsAFlatPagedEnvelope() throws Exception {
        when(members.list(any(Pageable.class))).thenReturn(new PageResponse<>(List.of(ALICE), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.pageable").doesNotExist());
    }

    @Test
    void hasNoDeleteEndpoint() throws Exception {
        mockMvc.perform(delete("/api/v1/members/1")).andExpect(status().isMethodNotAllowed());
    }
}
