package com.danielwetan.memberservice.controller;

import com.danielwetan.memberservice.dto.CreateMemberRequest;
import com.danielwetan.memberservice.dto.MemberResponse;
import com.danielwetan.memberservice.service.MemberService;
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
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Members")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/members")
class MemberController {

    private final MemberService members;

    @PostMapping
    @Operation(summary = "Register a member")
    ResponseEntity<MemberResponse> create(@Valid @RequestBody CreateMemberRequest request) {
        MemberResponse created = members.create(request);
        return ResponseEntity.created(URI.create("/api/v1/members/" + created.id())).body(created);
    }

    @GetMapping("/me")
    @Operation(summary = "Get the member record linked to the calling account")
    MemberResponse me(Authentication caller) {
        return members.getByEmail(caller.getName());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one member")
    MemberResponse get(@PathVariable Long id) {
        return members.getById(id);
    }

    @GetMapping
    @Operation(summary = "List members")
    PageResponse<MemberResponse> list(@ParameterObject @PageableDefault(sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return members.list(pageable);
    }
}
