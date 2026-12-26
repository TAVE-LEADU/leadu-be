package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.dto.MemberLoginRequest;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginTokens;
import com.leadu.leadu_backend.domain.auth.dto.RefreshTokenData;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.member.dto.MemberPinAuthResult;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.member.service.MemberPinAuthService;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberAuthService {

    private final StudyRepository studyRepository;
    private final MemberRepository memberRepository;
    private final MemberPinAuthService memberPinAuthService;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    public MemberLoginTokens login(
            String inviteCode,
            MemberLoginRequest request,
            String oldRefreshToken
    ) {
        // 초대 코드로 로그인 대상 스터디 조회
        Study study = studyRepository.findByInviteCode(inviteCode)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.STUDY_NOT_FOUND)
                );

        // PIN 검증 및 최초 참여 처리
        MemberPinAuthResult result = memberPinAuthService.authenticate(
                study.getId(),
                request.name(),
                request.pin()
        );

        // 동일 브라우저에서 해당 스터디에 재로그인하는 경우 기존 RT 삭제
        deleteMemberRefreshToken(oldRefreshToken, study.getId());

        String accessToken = jwtTokenService.generateMemberAccessToken(
                result.memberId(),
                result.authVersion()
        );

        String refreshToken = refreshTokenService.generateMemberRefreshToken(
                result.memberId(),
                result.authVersion()
        );

        return new MemberLoginTokens(accessToken, refreshToken);
    }

    @Transactional(readOnly = true)
    public String refresh(String inviteCode, String refreshToken) {

        // RT의 유효성 및 인증 유형 확인
        RefreshTokenData data = refreshTokenService.findRefreshTokenData(refreshToken);

        if (data == null || data.role() != AuthRole.MEMBER) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Study study = studyRepository.findByInviteCode(inviteCode)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN)
                );

        // RT를 발급받은 Member가 해당 스터디에 속하는지 확인
        Member member = memberRepository
                .findByIdAndStudyId(data.userId(), study.getId())
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN)
                );

        // Member의 현재 참여 상태 및 인증 버전 검증
        if (member.getLeader() != null
                || member.getJoinedAt() == null
                || member.getRemovedAt() != null
                || member.getAuthVersion() != data.authVersion()) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        return jwtTokenService.generateMemberAccessToken(
                member.getId(),
                member.getAuthVersion()
        );
    }

    public void logout(String inviteCode, String refreshToken) {
        Study study = studyRepository.findByInviteCode(inviteCode)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.STUDY_NOT_FOUND)
                );

        // 해당 스터디의 Member RT만 삭제
        deleteMemberRefreshToken(refreshToken, study.getId());
    }

    // 해당 스터디의 Member RT만 삭제
    private void deleteMemberRefreshToken(String token, Long studyId) {
        RefreshTokenData data =
                refreshTokenService.findRefreshTokenData(token);

        if (data != null
                && data.role() == AuthRole.MEMBER
                && memberRepository.findByIdAndStudyId(data.userId(), studyId).isPresent()
        ) {
            refreshTokenService.deleteRefreshToken(token);
        }
    }
}
