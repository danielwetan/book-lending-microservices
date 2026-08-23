package com.danielwetan.loanservice.controller;

import com.danielwetan.loanservice.service.ReservationReconciler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Reconciliation (service to service)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/reconciliation")
class ReconciliationController {

    private final ReservationReconciler reconciler;

    public record ReconciliationResult(int copiesReleased) {
    }

    @PostMapping
    @Operation(summary = "Return every reserved copy that has no active loan behind it")
    ReconciliationResult run() {
        return new ReconciliationResult(reconciler.run());
    }
}
