package com.danielwetan.bookservice.repository;

import com.danielwetan.bookservice.dto.ReservationSnapshot;
import com.danielwetan.bookservice.entity.Book;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbn(String isbn);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select new com.danielwetan.bookservice.dto.ReservationSnapshot(b.id, b.totalCopies - b.availableCopies)
            from Book b where b.availableCopies < b.totalCopies
            """)
    List<ReservationSnapshot> outstandingReservations();

    @Query("""
            select b from Book b
            where lower(b.title) like lower(concat('%', :title, '%'))
              and lower(b.author) like lower(concat('%', :author, '%'))
              and (:availableOnly = false or b.availableCopies > 0)
            """)
    Page<Book> search(@Param("title") String title,
                      @Param("author") String author,
                      @Param("availableOnly") boolean availableOnly,
                      Pageable pageable);
}
