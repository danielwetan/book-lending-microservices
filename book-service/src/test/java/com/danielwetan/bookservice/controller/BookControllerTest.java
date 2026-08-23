package com.danielwetan.bookservice.controller;

import com.danielwetan.bookservice.SliceSecurity;
import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.service.BookService;
import com.danielwetan.common.error.BookErrorCode;
import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.GlobalExceptionHandler;
import com.danielwetan.common.web.PageResponse;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ActiveProfiles("test")
@WebMvcTest(BookController.class)
@Import({SliceSecurity.class, GlobalExceptionHandler.class})
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookService books;

    private static final BookResponse REFACTORING =
            new BookResponse(1L, "Refactoring", "Martin Fowler", "9780134757599", 2, 2);

    @Test
    void answersCreatedWithALocationHeader() throws Exception {
        when(books.create(any())).thenReturn(REFACTORING);

        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Refactoring","author":"Martin Fowler",
                                 "isbn":"9780134757599","totalCopies":2}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/books/1"))
                .andExpect(jsonPath("$.availableCopies").value(2));
    }

    @Test
    void rejectsABlankTitleBeforeReachingTheService() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"  ","author":"Fowler","isbn":"9780134757599","totalCopies":2}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value(Matchers.containsString("title")));
    }

    @Test
    void rejectsZeroCopies() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"T","author":"A","isbn":"9780134757599","totalCopies":0}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusesATitleLongerThanTheColumn() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "x".repeat(501) + "\",\"author\":\"A\","
                                + "\"isbn\":\"9780134757599\",\"totalCopies\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void answersBadRequestOnUnreadableJson() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void refusesAContentTypeItCannotRead() throws Exception {
        mockMvc.perform(post("/api/v1/books").contentType(MediaType.TEXT_PLAIN).content("title=X"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void turnsAMissingBookIntoNotFound() throws Exception {
        when(books.getById(9L)).thenThrow(new BusinessException(BookErrorCode.BOOK_NOT_FOUND));

        mockMvc.perform(get("/api/v1/books/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"));
    }

    @Test
    void passesFiltersAndPagingThroughToTheService() throws Exception {
        when(books.search(any(), any(), any(Boolean.class), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(REFACTORING), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/books").param("title", "refac").param("availableOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.pageable").doesNotExist());

        verify(books).search(eq("refac"), any(), eq(true), any(Pageable.class));
    }

    @Test
    void answersNoContentOnDelete() throws Exception {
        mockMvc.perform(delete("/api/v1/books/1")).andExpect(status().isNoContent());
    }

    @Test
    void surfacesADeleteConflict() throws Exception {
        doThrow(new BusinessException(BookErrorCode.BOOK_HAS_LOANS)).when(books).delete(1L);

        mockMvc.perform(delete("/api/v1/books/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOK_HAS_LOANS"));
    }

    @Test
    void answersBadRequestWhenThePathVariableIsNotANumber() throws Exception {
        mockMvc.perform(get("/api/v1/books/not-a-number")).andExpect(status().isBadRequest());
    }

    @Test
    void updatesThroughPut() throws Exception {
        when(books.update(eq(1L), any())).thenReturn(REFACTORING);

        mockMvc.perform(put("/api/v1/books/1").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Refactoring","author":"Martin Fowler","totalCopies":2}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}
