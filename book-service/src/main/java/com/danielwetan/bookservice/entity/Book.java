package com.danielwetan.bookservice.entity;

import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.BookErrorCode;
import com.danielwetan.common.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Builder
@Table(name = "books")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Book extends BaseEntity {

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, length = 13)
    private String isbn;

    @Column(name = "total_copies", nullable = false)
    private int totalCopies;

    @Column(name = "available_copies", nullable = false)
    private int availableCopies;

    public int copiesOut() {
        return totalCopies - availableCopies;
    }

    public void reserveOneCopy() {
        if (availableCopies <= 0) {
            throw new BusinessException(BookErrorCode.BOOK_NOT_AVAILABLE);
        }
        availableCopies--;
    }

    public void releaseOneCopy() {
        if (availableCopies >= totalCopies) {
            throw new BusinessException(BookErrorCode.NOTHING_TO_RELEASE);
        }
        availableCopies++;
    }

    public void updateDetails(String title, String author, int totalCopies) {
        int out = copiesOut();
        if (totalCopies < out) {
            throw new BusinessException(BookErrorCode.TOTAL_COPIES_BELOW_RESERVED,
                    "%d copies are out, totalCopies cannot be set to %d".formatted(out, totalCopies));
        }
        this.title = title;
        this.author = author;
        this.totalCopies = totalCopies;
        this.availableCopies = totalCopies - out;
    }
}
