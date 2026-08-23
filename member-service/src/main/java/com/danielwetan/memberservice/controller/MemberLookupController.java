package com.danielwetan.memberservice.controller;

import com.danielwetan.memberservice.dto.MemberResponse;
import com.danielwetan.memberservice.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Lookup (service to service)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/members")
class MemberLookupController {

    private final MemberService members;

    @GetMapping("/{id}")
    @Operation(summary = "Confirm a member exists before a caller records something against them")
    MemberResponse get(@PathVariable Long id) {
        return members.getById(id);
    }

    @GetMapping
    @Operation(summary = "Resolve the member behind a login")
    MemberResponse byEmail(@RequestParam String email) {
        return members.getByEmail(email);
    }
}
