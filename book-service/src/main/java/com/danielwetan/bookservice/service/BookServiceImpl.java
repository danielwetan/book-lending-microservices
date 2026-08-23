package com.danielwetan.bookservice.service;

import com.danielwetan.bookservice.dto.BookResponse;
import com.danielwetan.bookservice.dto.CreateBookRequest;
import com.danielwetan.bookservice.dto.ReservationSnapshot;
import com.danielwetan.bookservice.dto.UpdateBookRequest;
import com.danielwetan.bookservice.entity.Book;
import com.danielwetan.bookservice.metrics.CatalogMetrics;
import com.danielwetan.bookservice.repository.BookRepository;
import com.danielwetan.common.error.BookErrorCode;
import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.CommonErrorCode;
import com.danielwetan.common.web.PageResponse;
import com.danielwetan.common.web.SortFields;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
class BookServiceImpl implements BookService {

    private static final Set<String> SORTABLE = Set.of("id", "title", "author", "isbn", "availableCopies");

    private final BookRepository books;
    private final CatalogMetrics metrics;

    @Override
    @Transactional
    public BookResponse create(CreateBookRequest request) {
        String isbn = normaliseIsbn(request.isbn());
        if (books.existsByIsbn(isbn)) {
            throw new BusinessException(BookErrorCode.ISBN_ALREADY_EXISTS);
        }
        Book saved = books.save(Book.builder()
                .title(request.title().trim())
                .author(request.author().trim())
                .isbn(isbn)
                .totalCopies(request.totalCopies())
                .availableCopies(request.totalCopies())
                .build());
        metrics.bookAdded();
        log.info("Book added id={} isbn={} copies={}", saved.getId(), saved.getIsbn(), saved.getTotalCopies());
        return BookResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BookResponse getById(Long id) {
        return BookResponse.from(require(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookResponse> search(String title, String author, boolean availableOnly, Pageable pageable) {
        return PageResponse.from(books.search(trimmed(title), trimmed(author), availableOnly,
                SortFields.check(pageable, SORTABLE)), BookResponse::from);
    }

    @Override
    @Transactional
    public BookResponse update(Long id, UpdateBookRequest request) {
        Book book = require(id);
        book.updateDetails(request.title().trim(), request.author().trim(), request.totalCopies());
        return BookResponse.from(book);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Book book = require(id);
        if (book.copiesOut() > 0) {
            throw new BusinessException(BookErrorCode.BOOK_HAS_LOANS);
        }
        books.delete(book);
        books.flush();
        log.info("Book deleted id={}", id);
    }

    @Override
    @Transactional
    public BookResponse reserveCopy(Long bookId) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new BusinessException(BookErrorCode.BOOK_NOT_FOUND));
        book.reserveOneCopy();
        metrics.copyReserved();
        log.info("Copy reserved bookId={} remaining={}", bookId, book.getAvailableCopies());
        return BookResponse.from(book);
    }

    @Override
    @Transactional
    public BookResponse releaseCopy(Long bookId) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new BusinessException(BookErrorCode.BOOK_NOT_FOUND));
        book.releaseOneCopy();
        metrics.copyReleased();
        log.info("Copy released bookId={} available={}", bookId, book.getAvailableCopies());
        return BookResponse.from(book);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservationSnapshot> outstandingReservations() {
        return books.outstandingReservations();
    }

    private Book require(Long id) {
        return books.findById(id).orElseThrow(() -> new BusinessException(BookErrorCode.BOOK_NOT_FOUND));
    }

    private static String normaliseIsbn(String raw) {
        String isbn = raw.replace("-", "").replace(" ", "").trim().toUpperCase();
        if (isbn.length() != 10 && isbn.length() != 13) {
            throw new BusinessException(CommonErrorCode.VALIDATION_FAILED,
                    "isbn must be 10 or 13 characters once separators are removed, was " + isbn.length());
        }
        return isbn;
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }
}
