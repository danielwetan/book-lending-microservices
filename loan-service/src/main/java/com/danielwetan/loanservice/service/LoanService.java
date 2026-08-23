package com.danielwetan.loanservice.service;

import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.danielwetan.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface LoanService {

    LoanResponse borrow(BorrowBookRequest request, Authentication caller);

    LoanResponse returnLoan(Long loanId, Authentication caller);

    LoanResponse getById(Long loanId, Authentication caller);

    PageResponse<LoanResponse> search(Long memberId, boolean activeOnly, Pageable pageable, Authentication caller);
}
