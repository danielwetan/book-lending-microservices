package com.danielwetan.memberservice.service;

import com.danielwetan.memberservice.dto.CreateMemberRequest;
import com.danielwetan.memberservice.dto.MemberResponse;
import com.danielwetan.common.web.PageResponse;
import org.springframework.data.domain.Pageable;

public interface MemberService {

    MemberResponse create(CreateMemberRequest request);

    MemberResponse getById(Long id);

    MemberResponse getByEmail(String email);

    PageResponse<MemberResponse> list(Pageable pageable);
}
