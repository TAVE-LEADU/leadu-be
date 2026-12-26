package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.member.dto.MemberListItemResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MemberQueryService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;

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

    @Transactional(readOnly = true)
    public List<MemberListItemResponse> getMembers(
            Long leaderId,
            Long studyId
    ) {
        // 요청한 스터디의 실제 운영자인지 검증
        studyRepository.findById(studyId)
                .filter(study -> study.getLeader().getId().equals(leaderId))
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.STUDY_NOT_FOUND)
                );

        // 현재 스터디에 속한 멤버 목록을 응답 DTO로 변환
        return memberRepository
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(studyId)
                .stream()
                .map(member -> new MemberListItemResponse(
                        member.getId(),
                        member.getName(),
                        member.getLeader() != null,
                        member.getJoinedAt()
                ))
                .toList();
    }
}
