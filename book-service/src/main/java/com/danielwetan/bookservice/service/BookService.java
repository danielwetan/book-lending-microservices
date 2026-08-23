package com.danielwetan.bookservice.service;

import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.dto.CreateBookRequest;
import com.danielwetan.bookservice.dto.ReservationSnapshot;
import com.danielwetan.bookservice.dto.UpdateBookRequest;
import com.danielwetan.common.web.PageResponse;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface BookService {

    BookResponse create(CreateBookRequest request);

    BookResponse getById(Long id);

    PageResponse<BookResponse> search(String title, String author, boolean availableOnly, Pageable pageable);

    BookResponse update(Long id, UpdateBookRequest request);

    void delete(Long id);

    BookResponse reserveCopy(Long bookId);

    BookResponse releaseCopy(Long bookId);

    List<ReservationSnapshot> outstandingReservations();

}
