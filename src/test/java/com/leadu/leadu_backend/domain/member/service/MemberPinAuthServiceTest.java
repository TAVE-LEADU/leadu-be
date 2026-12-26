package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.dto.MemberPinAuthResult;
import com.leadu.leadu_backend.domain.member.dto.MemberPinCandidate;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemberPinAuthServiceTest {

    private static final Long STUDY_ID = 10L;
    private static final Long MEMBER_ID = 7L;
    private static final String NAME = "홍길동";
    private static final String PIN = "0123";
    private static final String PIN_HASH = "test-pin-hash";

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder pinPasswordEncoder;

    @InjectMocks
    private MemberPinAuthService memberPinAuthService;

    private Leader leader;
    private Member member;

    @BeforeEach
    void setUp() {
        leader = new Leader(
                "test-google-id", "스터디장", "leader@example.com"
        );

        Study study = new Study(leader, "Spring 스터디", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        member = Member.createPinMember(study, PIN_HASH);
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
    }

    @Test
    @DisplayName("여러 PIN 후보 중 일치하는 Member를 찾아 최초 참여 정보를 등록한다")
    void firstLogin() {
        MemberPinCandidate wrongCandidate =
                new MemberPinCandidate(8L, "wrong-pin-hash", 0);

        MemberPinCandidate matchingCandidate =
                new MemberPinCandidate(MEMBER_ID, PIN_HASH, 0);

        // 첫 번째 후보는 PIN 불일치, 두 번째 후보는 PIN 일치
        when(memberRepository.findPinCandidates(STUDY_ID, NAME))
                .thenReturn(List.of(wrongCandidate, matchingCandidate));

        when(pinPasswordEncoder.matches(PIN, "wrong-pin-hash"))
                .thenReturn(false);

        when(pinPasswordEncoder.matches(PIN, PIN_HASH))
                .thenReturn(true);

        when(memberRepository.findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.of(member));

        MemberPinAuthResult result = memberPinAuthService.authenticate(
                STUDY_ID, "  홍길동  ", PIN
        );

        assertEquals(MEMBER_ID, result.memberId());
        assertEquals(0, result.authVersion());
        assertEquals(NAME, member.getName());
        assertNotNull(member.getJoinedAt());
        assertEquals(member.getJoinedAt(), member.getUpdatedAt());

        // 후보를 순차적으로 검증한 후 일치하는 Member에 락을 획득하는지 확인
        InOrder order = inOrder(memberRepository, pinPasswordEncoder);

        order.verify(memberRepository).findPinCandidates(STUDY_ID, NAME);
        order.verify(pinPasswordEncoder).matches(PIN, "wrong-pin-hash");
        order.verify(pinPasswordEncoder).matches(PIN, PIN_HASH);
        order.verify(memberRepository)
                .findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID);

        // PIN이 일치하지 않은 Member에는 락을 획득하지 않는다.
        verify(memberRepository, never())
                .findByIdAndStudyIdForUpdate(8L, STUDY_ID);
    }

    @Test
    @DisplayName("재로그인 시 기존 이름과 최초 참여 시각을 유지한다")
    void subsequentLogin() {
        member.join(NAME);

        Instant originalJoinedAt = member.getJoinedAt();
        Instant originalUpdatedAt = member.getUpdatedAt();

        mockMatchingPin();

        MemberPinAuthResult result = memberPinAuthService.authenticate(
                STUDY_ID, NAME, PIN
        );

        assertEquals(MEMBER_ID, result.memberId());
        assertEquals(NAME, member.getName());
        assertEquals(originalJoinedAt, member.getJoinedAt());
        assertEquals(originalUpdatedAt, member.getUpdatedAt());
    }

    @Test
    @DisplayName("잘못된 이름 또는 PIN 형식은 DB 조회 전에 거부한다")
    void rejectInvalidRequest() {
        String[][] invalidInputs = {
                {null, PIN},
                {NAME, null},
                {"  ", PIN},
                {"가".repeat(101), PIN},
                {NAME, "123"},
                {NAME, "12345"},
                {NAME, "abcd"}
        };

        for (String[] input : invalidInputs) {
            BusinessException exception = assertThrows(
                    BusinessException.class,
                    () -> memberPinAuthService.authenticate(
                            STUDY_ID, input[0], input[1]
                    )
            );

            assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        }

        verifyNoInteractions(memberRepository, pinPasswordEncoder);
    }

    @Test
    @DisplayName("일치하는 후보 Member가 없으면 인증을 거부한다")
    void rejectNoCandidate() {
        when(memberRepository.findPinCandidates(STUDY_ID, NAME))
                .thenReturn(List.of());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberPinAuthService.authenticate(STUDY_ID, NAME, PIN)
        );

        assertEquals(
                ErrorCode.INVALID_MEMBER_CREDENTIALS,
                exception.getErrorCode()
        );

        verifyNoInteractions(pinPasswordEncoder);
    }

    @Test
    @DisplayName("PIN이 일치하지 않으면 락을 획득하지 않고 인증을 거부한다")
    void rejectWrongPin() {
        when(memberRepository.findPinCandidates(STUDY_ID, NAME))
                .thenReturn(List.of(
                        new MemberPinCandidate(MEMBER_ID, PIN_HASH, 0)
                ));

        when(pinPasswordEncoder.matches(PIN, PIN_HASH))
                .thenReturn(false);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberPinAuthService.authenticate(STUDY_ID, NAME, PIN)
        );

        assertEquals(
                ErrorCode.INVALID_MEMBER_CREDENTIALS,
                exception.getErrorCode()
        );

        verify(memberRepository, never())
                .findByIdAndStudyIdForUpdate(anyLong(), anyLong());

        assertNull(member.getJoinedAt());
    }

    @Test
    @DisplayName("락 획득 후 다른 이름으로 참여한 Member의 로그인을 거부한다")
    void rejectDifferentRegisteredName() {
        // 후보 조회 이후 다른 로그인 요청이 먼저 참여 정보를 등록한 상황
        member.join("다른 이름");

        mockMatchingPin();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberPinAuthService.authenticate(STUDY_ID, NAME, PIN)
        );

        assertEquals(
                ErrorCode.INVALID_MEMBER_CREDENTIALS,
                exception.getErrorCode()
        );
        assertEquals("다른 이름", member.getName());
    }

    @ParameterizedTest
    @ValueSource(strings = {"pin", "version", "removed", "leader"})
    @DisplayName("PIN 검증 이후 변경된 인증 정보 및 참여 상태를 거부한다")
    void rejectChangedMemberState(String changedState) {
        // 후보 조회 당시 정보와 락 획득 후 조회한 Member의 상태 차이를 재현
        switch (changedState) {
            case "pin" ->
                    ReflectionTestUtils.setField(
                            member, "pinHash", "new-pin-hash"
                    );
            case "version" ->
                    ReflectionTestUtils.setField(member, "authVersion", 1);
            case "removed" ->
                    ReflectionTestUtils.setField(
                            member, "removedAt", Instant.now()
                    );
            case "leader" ->
                    ReflectionTestUtils.setField(member, "leader", leader);
            default -> fail("잘못된 테스트 조건");
        }

        mockMatchingPin();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberPinAuthService.authenticate(STUDY_ID, NAME, PIN)
        );

        assertEquals(
                ErrorCode.INVALID_MEMBER_CREDENTIALS,
                exception.getErrorCode()
        );
        assertNull(member.getJoinedAt());
    }

    // 정상적인 PIN 검증 및 락 조회 결과 설정
    private void mockMatchingPin() {
        MemberPinCandidate candidate =
                new MemberPinCandidate(MEMBER_ID, PIN_HASH, 0);

        when(memberRepository.findPinCandidates(STUDY_ID, NAME))
                .thenReturn(List.of(candidate));

        when(pinPasswordEncoder.matches(PIN, PIN_HASH))
                .thenReturn(true);

        when(memberRepository.findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.of(member));
    }
}
