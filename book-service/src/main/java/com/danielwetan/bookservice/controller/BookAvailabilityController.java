package com.danielwetan.bookservice.controller;

import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.dto.ReservationSnapshot;
import com.danielwetan.bookservice.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Availability (service to service)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/books")
class BookAvailabilityController {

    private final BookService books;

    @GetMapping("/reservations")
    @Operation(summary = "Every book with copies out, so a caller can reconcile against its own records")
    List<ReservationSnapshot> reservations() {
        return books.outstandingReservations();
    }

    @PostMapping("/{id}/reserve")
    @Operation(summary = "Take one copy off the shelf for a caller that is about to record a loan")
    BookResponse reserve(@PathVariable Long id) {
        return books.reserveCopy(id);
    }

    @PostMapping("/{id}/release")
    @Operation(summary = "Put one copy back, on return or when the caller compensates a failed loan")
    BookResponse release(@PathVariable Long id) {
        return books.releaseCopy(id);
    }
}
