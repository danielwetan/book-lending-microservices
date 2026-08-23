package com.danielwetan.memberservice.service;

import com.danielwetan.memberservice.dto.CreateMemberRequest;
import com.danielwetan.memberservice.dto.MemberResponse;
import com.danielwetan.memberservice.entity.Member;
import com.danielwetan.memberservice.metrics.RegisterMetrics;
import com.danielwetan.memberservice.repository.MemberRepository;
import com.danielwetan.common.error.BusinessException;
import com.danielwetan.common.error.MemberErrorCode;
import com.danielwetan.common.web.PageResponse;
import com.danielwetan.common.web.SortFields;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
class MemberServiceImpl implements MemberService {

    private static final Set<String> SORTABLE = Set.of("id", "name", "email");

    private final MemberRepository members;
    private final RegisterMetrics metrics;

    @Override
    @Transactional
    public MemberResponse create(CreateMemberRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (members.existsByEmailIgnoreCase(email)) {
            throw new BusinessException(MemberErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Member saved = members.save(Member.builder().name(request.name().trim()).email(email).build());
        metrics.memberRegistered();
        log.info("Member registered id={}", saved.getId());
        return MemberResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public MemberResponse getById(Long id) {
        return MemberResponse.from(members.findById(id)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND)));
    }

    @Override
    @Transactional(readOnly = true)
    public MemberResponse getByEmail(String email) {
        return MemberResponse.from(members.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_ACCOUNT_NOT_LINKED)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> list(Pageable pageable) {
        return PageResponse.from(members.findAll(SortFields.check(pageable, SORTABLE)), MemberResponse::from);
    }
}
