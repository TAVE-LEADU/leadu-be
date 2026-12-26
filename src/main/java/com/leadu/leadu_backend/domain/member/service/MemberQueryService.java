package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberQueryService {

    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public MemberMeResponse getMyInfo(Long memberId) {

        // 현재 인증된 스터디원의 참여 정보 조회
        Member member = memberRepository.findById(memberId)
                .filter(m -> m.getLeader() == null
                        && m.getJoinedAt() != null
                        && m.getRemovedAt() == null)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN)
                );

        return new MemberMeResponse(
                member.getId(),
                member.getName(),
                member.getStudy().getId(),
                member.getStudy().getName()
        );
    }
}
