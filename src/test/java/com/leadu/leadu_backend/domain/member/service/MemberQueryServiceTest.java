package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.dto.MemberListItemResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemberQueryServiceTest {

    private static final Long STUDY_ID = 10L;
    private static final Long LEADER_ID = 1L;
    private static final Long MEMBER_ID = 7L;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private MemberQueryService memberQueryService;

    private Leader leader;
    private Study study;
    private Member member;

    @BeforeEach
    void setUp() {
        leader = new Leader(
                "test-google-id", "스터디장", "leader@example.com"
        );
        ReflectionTestUtils.setField(leader, "id", LEADER_ID);

        study = new Study(leader, "Spring 스터디", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        member = Member.createPinMember(study, "pin-hash");
        member.join("홍길동");
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
    }

    @Test
    @DisplayName("스터디원이 본인의 참여 정보를 조회한다")
    void getMyInfo() {
        when(memberRepository.findById(MEMBER_ID))
                .thenReturn(Optional.of(member));

        MemberMeResponse response =
                memberQueryService.getMyInfo(MEMBER_ID);

        assertEquals(MEMBER_ID, response.memberId());
        assertEquals("홍길동", response.name());
        assertEquals(STUDY_ID, response.studyId());
        assertEquals("Spring 스터디", response.studyName());
    }

    @Test
    @DisplayName("존재하지 않는 Member의 본인 정보 조회를 거부한다")
    void rejectMissingMember() {
        when(memberRepository.findById(MEMBER_ID))
                .thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberQueryService.getMyInfo(MEMBER_ID)
        );

        assertEquals(
                ErrorCode.INVALID_ACCESS_TOKEN,
                exception.getErrorCode()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"leader", "not-joined", "removed"})
    @DisplayName("유효하지 않은 참여 상태의 Member 정보 조회를 거부한다")
    void rejectInvalidMemberState(String state) {
        switch (state) {
            case "leader" ->
                    ReflectionTestUtils.setField(member, "leader", leader);
            case "not-joined" ->
                    ReflectionTestUtils.setField(member, "joinedAt", null);
            case "removed" ->
                    ReflectionTestUtils.setField(member, "removedAt", Instant.now());
            default -> fail("잘못된 테스트 조건");
        }

        when(memberRepository.findById(MEMBER_ID))
                .thenReturn(Optional.of(member));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberQueryService.getMyInfo(MEMBER_ID)
        );

        assertEquals(
                ErrorCode.INVALID_ACCESS_TOKEN,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("스터디장이 스터디장 및 참여·미참여 멤버 목록을 조회한다")
    void getMembers() {
        Member leaderMember = Member.createLeaderMember(study);
        ReflectionTestUtils.setField(leaderMember, "id", 6L);

        Member pendingMember = Member.createPinMember(study, "pending-hash");
        ReflectionTestUtils.setField(pendingMember, "id", 8L);

        when(studyRepository.findById(STUDY_ID))
                .thenReturn(Optional.of(study));

        when(memberRepository
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of(leaderMember, member, pendingMember));

        List<MemberListItemResponse> responses =
                memberQueryService.getMembers(LEADER_ID, STUDY_ID);

        // 스터디장, 참여 완료 멤버, 미참여 멤버의 응답 정보 검증
        assertEquals(
                List.of(
                        new MemberListItemResponse(
                                6L, "스터디장", true, leaderMember.getJoinedAt()
                        ),
                        new MemberListItemResponse(
                                MEMBER_ID, "홍길동", false, member.getJoinedAt()
                        ),
                        new MemberListItemResponse(
                                8L, null, false, null
                        )
                ),
                responses
        );

        verify(memberRepository)
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID);
    }

    @Test
    @DisplayName("등록된 멤버가 없으면 빈 목록을 반환한다")
    void getEmptyMembers() {
        when(studyRepository.findById(STUDY_ID))
                .thenReturn(Optional.of(study));

        when(memberRepository
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of());

        assertTrue(
                memberQueryService.getMembers(LEADER_ID, STUDY_ID)
                        .isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("본인 소유가 아니거나 존재하지 않는 스터디의 멤버 조회를 거부한다")
    void rejectUnownedStudy(boolean exists) {
        when(studyRepository.findById(STUDY_ID))
                .thenReturn(exists ? Optional.of(study) : Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberQueryService.getMembers(2L, STUDY_ID)
        );

        assertEquals(
                ErrorCode.STUDY_NOT_FOUND,
                exception.getErrorCode()
        );

        // 스터디 소유권 검증에 실패하면 멤버를 조회하지 않음
        verifyNoInteractions(memberRepository);
    }
}
