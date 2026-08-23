package com.danielwetan.bookservice.controller;

import com.danielwetan.bookservice.dto.CreateBookRequest;
import com.danielwetan.bookservice.dto.UpdateBookRequest;
import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.service.BookService;
import com.danielwetan.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Books")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/books")
class BookController {

    private final BookService books;

    @PostMapping
    @Operation(summary = "Add a book to the catalog")
    ResponseEntity<BookResponse> create(@Valid @RequestBody CreateBookRequest request) {
        BookResponse created = books.create(request);
        return ResponseEntity.created(URI.create("/api/v1/books/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one book")
    BookResponse get(@PathVariable Long id) {
        return books.getById(id);
    }

    @GetMapping
    @Operation(summary = "List books, optionally filtered by title, author or availability")
    PageResponse<BookResponse> list(@RequestParam(required = false) String title,
                                    @RequestParam(required = false) String author,
                                    @RequestParam(defaultValue = "false") boolean availableOnly,
                                    @ParameterObject @PageableDefault(sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return books.search(title, author, availableOnly, pageable);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a book's details")
    BookResponse update(@PathVariable Long id, @Valid @RequestBody UpdateBookRequest request) {
        return books.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a book that has no copies out")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        books.delete(id);
        return ResponseEntity.noContent().build();
    }
}
