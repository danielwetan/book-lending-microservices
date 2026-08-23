package com.danielwetan.loanservice.controller;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.GlobalExceptionHandler;
import com.danielwetan.common.error.LoanErrorCode;
import com.danielwetan.common.web.PageResponse;
import com.danielwetan.loanservice.SliceSecurity;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.danielwetan.loanservice.service.LoanService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ActiveProfiles("test")
@WebMvcTest(LoanController.class)
@Import({SliceSecurity.class, GlobalExceptionHandler.class})
@WithMockUser(username = "alice@example.com", roles = "MEMBER")
class LoanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoanService loans;

    private static final LoanResponse ACTIVE = new LoanResponse(1L, 9L, 1L,
            Instant.parse("2026-03-01T09:00:00Z"), LocalDate.of(2026, 3, 15), null, false);

    @Test
    void answersCreatedWithALocationHeaderOnBorrow() throws Exception {
        when(loans.borrow(any(), any(Authentication.class))).thenReturn(ACTIVE);

        mockMvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId":9,"memberId":1}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/loans/1"))
                .andExpect(jsonPath("$.dueDate").value("2026-03-15"))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void handsTheAuthenticatedCallerToTheService() throws Exception {
        when(loans.borrow(any(), any(Authentication.class))).thenReturn(ACTIVE);

        mockMvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"bookId":9,"memberId":1}"""));

        verify(loans).borrow(any(), ArgumentMatchers.argThat(
                caller -> caller.getName().equals("alice@example.com")));
    }

    @Test
    void rejectsABorrowWithNoBookId() throws Exception {
        mockMvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":1}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void answersOkOnReturnWithNoRequestBody() throws Exception {
        when(loans.returnLoan(eq(1L), any(Authentication.class))).thenReturn(
                new LoanResponse(1L, 9L, 1L, Instant.parse("2026-03-01T09:00:00Z"),
                        LocalDate.of(2026, 3, 15), Instant.parse("2026-03-02T09:00:00Z"), false));

        mockMvc.perform(post("/api/v1/loans/1/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedAt").value("2026-03-02T09:00:00Z"));
    }

    @Test
    void surfacesARuleRejectionAsAConflict() throws Exception {
        when(loans.borrow(any(), any(Authentication.class)))
                .thenThrow(new BusinessException(LoanErrorCode.LOAN_LIMIT_REACHED));

        mockMvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId":9,"memberId":1}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"));
    }

    @Test
    void surfacesAnUnreachableCatalogAsServiceUnavailable() throws Exception {
        when(loans.borrow(any(), any(Authentication.class)))
                .thenThrow(new BusinessException(LoanErrorCode.BOOK_SERVICE_UNAVAILABLE));

        mockMvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookId":9,"memberId":1}"""))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("BOOK_SERVICE_UNAVAILABLE"));
    }

    @Test
    void surfacesAnOwnershipRejectionAsForbidden() throws Exception {
        when(loans.getById(eq(4L), any(Authentication.class)))
                .thenThrow(new BusinessException(LoanErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/loans/4"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void passesTheMemberAndStatusFiltersThrough() throws Exception {
        when(loans.search(any(), any(Boolean.class), any(Pageable.class), any(Authentication.class)))
                .thenReturn(new PageResponse<>(List.of(ACTIVE), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/loans").param("memberId", "1").param("activeOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].bookId").value(9));

        verify(loans).search(eq(1L), eq(true), any(Pageable.class), any(Authentication.class));
    }
}
