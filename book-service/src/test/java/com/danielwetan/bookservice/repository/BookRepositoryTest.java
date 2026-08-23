package com.danielwetan.bookservice.repository;

import com.danielwetan.bookservice.ApiTestBase;
import com.danielwetan.bookservice.entity.Book;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class BookRepositoryTest extends ApiTestBase {

    @Autowired
    private BookRepository books;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Book book(String isbn, int total, int available) {
        return Book.builder().title("Domain-Driven Design").author("Eric Evans").isbn(isbn)
                .totalCopies(total).availableCopies(available).build();
    }

    @Test
    void rejectsASecondBookWithTheSameIsbn() {
        books.saveAndFlush(book("9780321125217", 3, 3));

        assertThatThrownBy(() -> books.saveAndFlush(book("9780321125217", 1, 1)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_books_isbn");
    }

    @Test
    void rejectsNegativeAvailableCopies() {
        assertThatThrownBy(() -> books.saveAndFlush(book("9780321125217", 1, -1)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_books_available_not_negative");
    }

    @Test
    void rejectsMoreAvailableCopiesThanTotalCopies() {
        assertThatThrownBy(() -> books.saveAndFlush(book("9780321125217", 2, 3)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_books_available_within_total");
    }

    @Test
    void selectsForUpdateInsideATransaction() {
        Book saved = books.saveAndFlush(book("9780321125217", 2, 2));

        Long locked = transactionTemplate.execute(status ->
                books.findByIdForUpdate(saved.getId()).map(Book::getId).orElse(null));

        assertThat(locked).isEqualTo(saved.getId());
    }

    @Test
    void filtersOnTitleAuthorAndAvailability() {
        books.saveAndFlush(book("9780321125217", 2, 2));
        books.saveAndFlush(Book.builder().title("Refactoring").author("Fowler").isbn("9780134757599")
                .totalCopies(1).availableCopies(0).build());

        assertThat(books.search("refactoring", "", false, PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
        assertThat(books.search("", "evans", false, PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
        assertThat(books.search("", "", true, PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
    }
}
