package com.leadu.leadu_backend.domain.submission.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.submission.dto.ThisWeekResponse;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.entity.SubmissionContent;
import com.leadu.leadu_backend.domain.submission.repository.SubmissionRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThisWeekServiceTest {

    private static final Long STUDY_ID = 10L;
    private static final Long MEMBER_ID = 20L;

    // 1주차 목 12/3 23:59 마감, 일 12/6 23:59 지각 마감 (4주)
    private static final LocalDateTime FIRST_DEADLINE = LocalDateTime.of(2026, 12, 3, 23, 59);
    private static final LocalDateTime FIRST_LATE_DEADLINE = LocalDateTime.of(2026, 12, 6, 23, 59);

    @Mock
    private StudySessionRepository studySessionRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private ThisWeekService thisWeekService;

    private Study study;
    private Member member;
    private List<StudySession> sessions;

    @BeforeEach
    void setUp() {
        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        ReflectionTestUtils.setField(leader, "id", 1L);
        study = new Study(leader, "UI 디자인 입문", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        member = Member.createPinMember(study, "pin-hash");
        member.join("김팀원");
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);

        when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
        when(memberRepository.findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of(member, member, member));
        givenSessions(4, true);
    }

    @Test
    void 마감_전이면_그_주가_이번_주이고_제출할_수_있다() {
        Assignment week1 = givenPublished(1);
        when(submissionRepository.countByAssignmentId(week1.getId())).thenReturn(2);

        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.minusDays(1));

        assertEquals(1, response.weekNo());
        assertEquals(4, response.totalWeeks());
        assertEquals(3, response.weeksLeft());
        assertTrue(response.published());
        assertTrue(response.submittable());
        assertFalse(response.late());
        assertEquals(2, response.teamSubmittedCount());
        assertEquals(3, response.teamMemberCount());
        assertNull(response.mySubmission());
        assertFalse(response.ended());
    }

    @Test
    void 지각_기간에_안_냈으면_지각_제출할_수_있다() {
        givenPublished(1);

        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.plusDays(1));

        assertEquals(1, response.weekNo());
        assertTrue(response.late());
        assertTrue(response.submittable());
    }

    @Test
    void 지각_기간에_이미_냈으면_제출할_수_없다() {
        Assignment week1 = givenPublished(1);
        Submission mine = Submission.of(
                week1, member, new SubmissionContent("https://figma.com", null, List.of(), null, null),
                FIRST_DEADLINE.minusHours(1)
        );
        when(submissionRepository.findByAssignmentIdAndMemberId(week1.getId(), MEMBER_ID))
                .thenReturn(Optional.of(mine));

        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.plusDays(1));

        assertFalse(response.submittable());
        assertNotNull(response.mySubmission());
    }

    @Test
    void 지각_마감이_지나면_다음_주로_넘어간다() {
        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_LATE_DEADLINE.plusMinutes(1));

        assertEquals(2, response.weekNo());
        assertFalse(response.late());
    }

    @Test
    void 지각을_안_받으면_마감_직후_다음_주로_넘어간다() {
        givenSessions(4, false);

        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.plusMinutes(1));

        assertEquals(2, response.weekNo());
        assertNull(response.lateDeadlineAt());
    }

    @Test
    void 공개_전_주차면_제출할_수_없다() {
        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.minusDays(1));

        assertFalse(response.published());
        assertFalse(response.submittable());
        assertEquals(0, response.teamSubmittedCount());
    }

    @Test
    void 모든_주가_끝나면_ended다() {
        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_LATE_DEADLINE.plusWeeks(4));

        assertTrue(response.ended());
        assertNull(response.weekNo());
        assertEquals(4, response.totalWeeks());
    }

    @Test
    void 휴강한_주는_건너뛴다() {
        // 1주차 휴강 → 2주차 마감이던 줄이 1주차가 됨
        sessions.get(0).cancel();
        for (int i = 1; i < sessions.size(); i++) {
            sessions.get(i).changeWeek(i);
        }

        ThisWeekResponse response = thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE.minusDays(1));

        assertEquals(1, response.weekNo());
        assertEquals(FIRST_DEADLINE.plusWeeks(1), response.deadlineAt());
        assertEquals(3, response.totalWeeks());
    }

    @Test
    void 회차가_없으면_404다() {
        when(studySessionRepository.findByStudyIdOrderByDeadlineAt(STUDY_ID)).thenReturn(List.of());

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> thisWeekService.getThisWeek(MEMBER_ID, FIRST_DEADLINE)
        );

        assertEquals(ErrorCode.SESSION_NOT_FOUND, e.getErrorCode());
    }

    private void givenSessions(int weeks, boolean acceptLate) {
        sessions = new ArrayList<>();
        for (int week = 1; week <= weeks; week++) {
            LocalDateTime late = acceptLate ? FIRST_LATE_DEADLINE.plusWeeks(week - 1) : null;
            sessions.add(StudySession.of(study, week, FIRST_DEADLINE.plusWeeks(week - 1), late));
        }
        when(studySessionRepository.findByStudyIdOrderByDeadlineAt(STUDY_ID)).thenReturn(sessions);
        when(assignmentRepository.findByStudyIdAndWeekNo(eq(STUDY_ID), anyInt())).thenReturn(Optional.empty());
    }

    private Assignment givenPublished(int weekNo) {
        Assignment assignment = Assignment.publish(study, weekNo);
        ReflectionTestUtils.setField(assignment, "id", 100L + weekNo);
        when(assignmentRepository.findByStudyIdAndWeekNo(STUDY_ID, weekNo)).thenReturn(Optional.of(assignment));
        return assignment;
    }
}
