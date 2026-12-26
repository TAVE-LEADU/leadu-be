package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.dto.MemberLoginRequest;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginTokens;
import com.leadu.leadu_backend.domain.auth.dto.RefreshTokenData;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.dto.MemberPinAuthResult;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.member.service.MemberPinAuthService;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemberAuthServiceTest {

    private static final Long STUDY_ID = 10L;
    private static final Long MEMBER_ID = 7L;
    private static final int AUTH_VERSION = 2;

    private static final String INVITE_CODE = "invite-code";
    private static final String RT = "member-refresh-token";

    private static final MemberLoginRequest REQUEST =
            new MemberLoginRequest("홍길동", "0123");

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private MemberPinAuthService memberPinAuthService;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private MemberAuthService memberAuthService;

    private Study study;
    private Member member;

    @BeforeEach
    void setUp() {
        Leader leader = new Leader(
                "test-google-id", "스터디장", "leader@example.com"
        );

        study = new Study(leader, "Spring 스터디", INVITE_CODE);
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        member = Member.createPinMember(study, "pin-hash");
        member.join("홍길동");

        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        ReflectionTestUtils.setField(member, "authVersion", AUTH_VERSION);
    }

    @ParameterizedTest
    @ValueSource(strings = {"new", "same-study", "other-study", "leader"})
    @DisplayName("로그인 시 Member AT와 RT를 발급하고 같은 스터디의 기존 RT만 삭제한다")
    void login(String scenario) {
        String oldToken = scenario.equals("new") ? null : RT;

        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.of(study));

        when(memberPinAuthService.authenticate(
                STUDY_ID, REQUEST.name(), REQUEST.pin()
        )).thenReturn(new MemberPinAuthResult(MEMBER_ID, AUTH_VERSION));

        switch (scenario) {
            case "same-study" -> {
                when(refreshTokenService.findRefreshTokenData(RT))
                        .thenReturn(new RefreshTokenData(
                                AuthRole.MEMBER, MEMBER_ID, 0
                        ));

                when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                        .thenReturn(Optional.of(member));
            }
            case "other-study" -> {
                when(refreshTokenService.findRefreshTokenData(RT))
                        .thenReturn(new RefreshTokenData(
                                AuthRole.MEMBER, MEMBER_ID, 0
                        ));

                when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                        .thenReturn(Optional.empty());
            }
            case "leader" ->
                    when(refreshTokenService.findRefreshTokenData(RT))
                            .thenReturn(new RefreshTokenData(
                                    AuthRole.LEADER, MEMBER_ID, null
                            ));
            case "new" -> {
                // 기존 RT 쿠키 없음
            }
            default -> fail("잘못된 테스트 조건");
        }

        when(jwtTokenService.generateMemberAccessToken(
                MEMBER_ID, AUTH_VERSION
        )).thenReturn("new-at");

        when(refreshTokenService.generateMemberRefreshToken(
                MEMBER_ID, AUTH_VERSION
        )).thenReturn("new-rt");

        MemberLoginTokens tokens = memberAuthService.login(
                INVITE_CODE, REQUEST, oldToken
        );

        assertEquals("new-at", tokens.accessToken());
        assertEquals("new-rt", tokens.refreshToken());

        verify(jwtTokenService).generateMemberAccessToken(
                MEMBER_ID, AUTH_VERSION
        );

        verify(refreshTokenService).generateMemberRefreshToken(
                MEMBER_ID, AUTH_VERSION
        );

        if (scenario.equals("same-study")) {
            verify(refreshTokenService).deleteRefreshToken(RT);
        } else {
            verify(refreshTokenService, never()).deleteRefreshToken(any());
        }
    }

    @Test
    @DisplayName("PIN 인증에 실패하면 토큰을 발급하거나 기존 RT를 삭제하지 않는다")
    void rejectFailedLogin() {
        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.of(study));

        when(memberPinAuthService.authenticate(
                STUDY_ID, REQUEST.name(), REQUEST.pin()
        )).thenThrow(
                new BusinessException(ErrorCode.INVALID_MEMBER_CREDENTIALS)
        );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberAuthService.login(INVITE_CODE, REQUEST, RT)
        );

        assertEquals(
                ErrorCode.INVALID_MEMBER_CREDENTIALS,
                exception.getErrorCode()
        );

        verifyNoInteractions(jwtTokenService, refreshTokenService);
    }

    @Test
    @DisplayName("존재하지 않는 초대 코드로 로그인을 시도하면 404 처리한다")
    void rejectInvalidInviteCode() {
        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberAuthService.login(INVITE_CODE, REQUEST, RT)
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, exception.getErrorCode());

        verifyNoInteractions(
                memberPinAuthService, jwtTokenService, refreshTokenService
        );
    }

    @Test
    @DisplayName("유효한 Member RT로 AT를 재발급하고 기존 RT는 유지한다")
    void refresh() {
        mockRefreshMember();

        when(jwtTokenService.generateMemberAccessToken(
                MEMBER_ID, AUTH_VERSION
        )).thenReturn("new-at");

        String accessToken = memberAuthService.refresh(INVITE_CODE, RT);

        assertEquals("new-at", accessToken);

        verify(jwtTokenService).generateMemberAccessToken(
                MEMBER_ID, AUTH_VERSION
        );

        verify(refreshTokenService, never())
                .generateMemberRefreshToken(anyLong(), anyInt());

        verify(refreshTokenService, never()).deleteRefreshToken(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "leader"})
    @DisplayName("유효하지 않은 RT 및 Leader RT로 AT를 재발급할 수 없다")
    void rejectInvalidRefreshToken(String scenario) {
        RefreshTokenData data = scenario.equals("leader")
                ? new RefreshTokenData(AuthRole.LEADER, MEMBER_ID, null)
                : null;

        when(refreshTokenService.findRefreshTokenData(RT))
                .thenReturn(data);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberAuthService.refresh(INVITE_CODE, RT)
        );

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());

        verifyNoInteractions(
                studyRepository, memberRepository, jwtTokenService
        );
    }

    @Test
    @DisplayName("다른 스터디의 Member RT로 AT를 재발급할 수 없다")
    void rejectOtherStudyRefreshToken() {
        when(refreshTokenService.findRefreshTokenData(RT))
                .thenReturn(new RefreshTokenData(
                        AuthRole.MEMBER, MEMBER_ID, AUTH_VERSION
                ));

        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.of(study));

        when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberAuthService.refresh(INVITE_CODE, RT)
        );

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());

        verifyNoInteractions(jwtTokenService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"leader", "not-joined", "removed", "version"})
    @DisplayName("현재 Member의 인증 상태가 유효하지 않으면 AT 재발급을 거부한다")
    void rejectInvalidMemberState(String scenario) {
        // 각 검증 조건이 독립적으로 동작하는지 확인
        switch (scenario) {
            case "leader" ->
                    ReflectionTestUtils.setField(
                            member, "leader", study.getLeader()
                    );
            case "not-joined" ->
                    ReflectionTestUtils.setField(member, "joinedAt", null);
            case "removed" ->
                    ReflectionTestUtils.setField(
                            member, "removedAt", Instant.now()
                    );
            case "version" ->
                    ReflectionTestUtils.setField(
                            member, "authVersion", AUTH_VERSION + 1
                    );
            default -> fail("잘못된 테스트 조건");
        }

        mockRefreshMember();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberAuthService.refresh(INVITE_CODE, RT)
        );

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());

        verifyNoInteractions(jwtTokenService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"same-study", "other-study", "leader", "missing"})
    @DisplayName("로그아웃 시 해당 스터디의 Member RT만 삭제한다")
    void logout(String scenario) {
        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.of(study));

        switch (scenario) {
            case "same-study" -> {
                when(refreshTokenService.findRefreshTokenData(RT))
                        .thenReturn(new RefreshTokenData(
                                AuthRole.MEMBER, MEMBER_ID, 0
                        ));

                when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                        .thenReturn(Optional.of(member));
            }
            case "other-study" -> {
                when(refreshTokenService.findRefreshTokenData(RT))
                        .thenReturn(new RefreshTokenData(
                                AuthRole.MEMBER, MEMBER_ID, AUTH_VERSION
                        ));

                when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                        .thenReturn(Optional.empty());
            }
            case "leader" ->
                    when(refreshTokenService.findRefreshTokenData(RT))
                            .thenReturn(new RefreshTokenData(
                                    AuthRole.LEADER, MEMBER_ID, null
                            ));
            case "missing" ->
                    when(refreshTokenService.findRefreshTokenData(RT))
                            .thenReturn(null);
            default -> fail("잘못된 테스트 조건");
        }

        assertDoesNotThrow(
                () -> memberAuthService.logout(INVITE_CODE, RT)
        );

        if (scenario.equals("same-study")) {
            verify(refreshTokenService).deleteRefreshToken(RT);
        } else {
            verify(refreshTokenService, never()).deleteRefreshToken(any());
        }

        verifyNoInteractions(jwtTokenService, memberPinAuthService);
    }

    // 정상적인 Member RT 및 스터디 소속 조회 결과 설정
    private void mockRefreshMember() {
        when(refreshTokenService.findRefreshTokenData(RT))
                .thenReturn(new RefreshTokenData(
                        AuthRole.MEMBER, MEMBER_ID, AUTH_VERSION
                ));

        when(studyRepository.findByInviteCode(INVITE_CODE))
                .thenReturn(Optional.of(study));

        when(memberRepository.findByIdAndStudyId(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.of(member));
    }
}