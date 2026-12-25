package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.member.dto.MemberPinAuthResult;
import com.leadu.leadu_backend.domain.member.dto.MemberPinCandidate;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberPinAuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder pinPasswordEncoder;

    @Transactional
    public MemberPinAuthResult authenticate(
            Long studyId,
            String name,
            String pin
    ) {
        if (name == null || pin == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        String normalizedName = name.strip();

        if (normalizedName.isBlank()
                || normalizedName.length() > 100
                || !pin.matches("[0-9]{4}")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        // 입력한 PIN과 일치하는 후보 Member 조회
        MemberPinCandidate candidate =
                findMatchingCandidate(studyId, normalizedName, pin);

        // 인증 대상 Member에 락을 획득하고 최신 상태 조회
        Member member = memberRepository
                .findByIdAndStudyIdForUpdate(candidate.memberId(), studyId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.INVALID_MEMBER_CREDENTIALS)
                );

        // PIN 검증 이후 인증 정보나 참여 상태가 변경되었는지 확인
        if (member.getLeader() != null
                || member.getRemovedAt() != null
                || !candidate.pinHash().equals(member.getPinHash())
                || member.getAuthVersion() != candidate.authVersion()) {
            throw new BusinessException(ErrorCode.INVALID_MEMBER_CREDENTIALS);
        }

        if (member.getJoinedAt() == null) {
            // 최초 로그인: 이름 및 참여 시각 등록
            member.join(normalizedName);
        } else if (!normalizedName.equals(member.getName())) {
            // 재로그인: 기존 이름과 일치하는지 검증
            throw new BusinessException(ErrorCode.INVALID_MEMBER_CREDENTIALS);
        }

        return new MemberPinAuthResult(
                member.getId(),
                member.getAuthVersion()
        );
    }

    // 후보 Member의 PIN 해시를 순차적으로 검증
    private MemberPinCandidate findMatchingCandidate(
            Long studyId,
            String name,
            String pin
    ) {
        for (MemberPinCandidate candidate :
                memberRepository.findPinCandidates(studyId, name)) {

            if (pinPasswordEncoder.matches(pin, candidate.pinHash())) {
                return candidate;
            }
        }

        throw new BusinessException(ErrorCode.INVALID_MEMBER_CREDENTIALS);
    }

}
