package com.danielwetan.loanservice.controller;

import com.danielwetan.loanservice.dto.BorrowBookRequest;
import com.danielwetan.loanservice.dto.LoanResponse;
import com.danielwetan.loanservice.service.LoanService;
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
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Loans")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/loans")
class LoanController {

    private final LoanService loans;

    @PostMapping
    @Operation(summary = "Borrow a book")
    ResponseEntity<LoanResponse> borrow(@Valid @RequestBody BorrowBookRequest request, Authentication caller) {
        LoanResponse loan = loans.borrow(request, caller);
        return ResponseEntity.created(URI.create("/api/v1/loans/" + loan.id())).body(loan);
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Return a borrowed book")
    LoanResponse returnLoan(@PathVariable Long id, Authentication caller) {
        return loans.returnLoan(id, caller);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one loan")
    LoanResponse get(@PathVariable Long id, Authentication caller) {
        return loans.getById(id, caller);
    }

    @GetMapping
    @Operation(summary = "List loans; members only ever see their own")
    PageResponse<LoanResponse> list(@RequestParam(required = false) Long memberId,
                                    @RequestParam(defaultValue = "false") boolean activeOnly,
                                    @ParameterObject @PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable,
                                    Authentication caller) {
        return loans.search(memberId, activeOnly, pageable, caller);
    }
}
