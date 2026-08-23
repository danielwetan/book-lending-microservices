package com.danielwetan.bookservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.danielwetan.bookservice.dto.CreateBookRequest;
import com.danielwetan.bookservice.dto.UpdateBookRequest;
import com.danielwetan.bookservice.entity.Book;
import com.danielwetan.bookservice.metrics.CatalogMetrics;
import com.danielwetan.bookservice.repository.BookRepository;
import com.danielwetan.common.error.BookErrorCode;
import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.CommonErrorCode;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {

    @Mock
    private BookRepository books;

    @Mock
    private CatalogMetrics metrics;

    @InjectMocks
    private BookServiceImpl service;

    private Book book(int total, int available) {
        return Book.builder().title("Refactoring").author("Fowler").isbn("9780134757599")
                .totalCopies(total).availableCopies(available).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"978-0-13-475759-9", "978 0 13 475759 9", "  9780134757599  "})
    void storesEveryIsbnFormatAsTheSameDigits(String submitted) {
        when(books.existsByIsbn("9780134757599")).thenReturn(false);
        when(books.save(any(Book.class))).thenAnswer(call -> call.getArgument(0));

        service.create(new CreateBookRequest("Refactoring", "Fowler", submitted, 2));

        ArgumentCaptor<Book> saved = ArgumentCaptor.forClass(Book.class);
        verify(books).save(saved.capture());
        assertThat(saved.getValue().getIsbn()).isEqualTo("9780134757599");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678901234567", "123456789", "12345678901", "978-0-13-475759-9-9-9"})
    void refusesAnIsbnThatIsNotTenOrThirteenCharactersOnceNormalised(String isbn) {
        assertThatThrownBy(() -> service.create(new CreateBookRequest("Refactoring", "Fowler", isbn, 1)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(CommonErrorCode.VALIDATION_FAILED);
        verify(books, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0134757599", "013475759X", "9780134757599", "978-0-13-475759-9"})
    void acceptsBothIsbnLengths(String isbn) {
        when(books.existsByIsbn(any())).thenReturn(false);
        when(books.save(any(Book.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.create(new CreateBookRequest("Refactoring", "Fowler", isbn, 1)).isbn())
                .doesNotContain("-");
    }

    @Test
    void makesEveryCopyAvailableOnANewBook() {
        when(books.existsByIsbn(any())).thenReturn(false);
        when(books.save(any(Book.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.create(new CreateBookRequest("Refactoring", "Fowler", "9780134757599", 4)).availableCopies())
                .isEqualTo(4);
        verify(metrics).bookAdded();
    }

    @Test
    void refusesADuplicateIsbnWithoutHittingSave() {
        when(books.existsByIsbn("9780134757599")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateBookRequest("Refactoring", "Fowler", "9780134757599", 1)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.ISBN_ALREADY_EXISTS);
        verify(books, never()).save(any());
    }

    @Test
    void reportsAMissingBook() {
        when(books.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.BOOK_NOT_FOUND);
    }

    @Test
    void keepsCopiesOutIntactWhenTotalCopiesChanges() {
        when(books.findById(1L)).thenReturn(Optional.of(book(3, 1)));

        var updated = service.update(1L, new UpdateBookRequest("Refactoring", "Fowler", 6));

        assertThat(updated.totalCopies()).isEqualTo(6);
        assertThat(updated.availableCopies()).isEqualTo(4);
    }

    @Test
    void refusesToDropTotalCopiesBelowWhatIsOut() {
        when(books.findById(1L)).thenReturn(Optional.of(book(3, 1)));

        assertThatThrownBy(() -> service.update(1L, new UpdateBookRequest("Refactoring", "Fowler", 1)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.TOTAL_COPIES_BELOW_RESERVED);
    }

    @Test
    void refusesToDeleteABookWithCopiesOut() {
        when(books.findById(1L)).thenReturn(Optional.of(book(2, 1)));

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.BOOK_HAS_LOANS);
        verify(books, never()).delete(any());
    }

    @Test
    void reservesThroughTheLockedRow() {
        Book locked = book(2, 2);
        when(books.findByIdForUpdate(1L)).thenReturn(Optional.of(locked));

        service.reserveCopy(1L);

        assertThat(locked.getAvailableCopies()).isEqualTo(1);
        verify(metrics).copyReserved();
        verify(books, never()).findById(any());
    }

    @Test
    void refusesToReserveWhenNothingIsAvailable() {
        when(books.findByIdForUpdate(1L)).thenReturn(Optional.of(book(2, 0)));

        assertThatThrownBy(() -> service.reserveCopy(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.BOOK_NOT_AVAILABLE);
    }

    @Test
    void refusesToReleaseMoreCopiesThanExist() {
        when(books.findByIdForUpdate(1L)).thenReturn(Optional.of(book(2, 2)));

        assertThatThrownBy(() -> service.releaseCopy(1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.NOTHING_TO_RELEASE);
    }

    @Test
    void reportsAMissingBookWhenReserving() {
        when(books.findByIdForUpdate(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reserveCopy(9L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(BookErrorCode.BOOK_NOT_FOUND);
    }
}
