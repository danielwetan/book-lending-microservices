package com.danielwetan.loanservice.repository;

import com.danielwetan.loanservice.entity.Loan;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    @Query(value = "select pg_advisory_xact_lock(:memberId)", nativeQuery = true)
    void lockMemberForBorrowing(@Param("memberId") Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(@Param("id") Long id);

    @Query("select count(l) from Loan l where l.memberId = :memberId and l.returnedAt is null")
    long countActiveByMember(@Param("memberId") Long memberId);

    @Query("""
            select case when count(l) > 0 then true else false end from Loan l
            where l.memberId = :memberId and l.returnedAt is null and l.dueDate < :today
            """)
    boolean existsOverdueByMember(@Param("memberId") Long memberId, @Param("today") LocalDate today);

    @Query("""
            select new com.danielwetan.loanservice.repository.ActiveLoanCount(l.bookId, count(l))
            from Loan l where l.returnedAt is null group by l.bookId
            """)
    List<ActiveLoanCount> countActiveGroupedByBook();

    @Query("""
            select l from Loan l
            where (:allMembers = true or l.memberId = :memberId)
              and (:activeOnly = false or l.returnedAt is null)
            """)
    Page<Loan> search(@Param("allMembers") boolean allMembers,
                      @Param("memberId") long memberId,
                      @Param("activeOnly") boolean activeOnly,
                      Pageable pageable);
}
