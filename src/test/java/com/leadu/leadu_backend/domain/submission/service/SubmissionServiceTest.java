package com.leadu.leadu_backend.domain.submission.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.domain.submission.dto.MemberSubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.MySubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionStatus;
import com.leadu.leadu_backend.domain.submission.entity.Difficulty;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.entity.SubmissionContent;
import com.leadu.leadu_backend.domain.submission.entity.TimeSpent;
import com.leadu.leadu_backend.domain.submission.repository.SubmissionRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceTest {

    private static final Long LEADER_ID = 1L;
    private static final Long STUDY_ID = 10L;
    private static final Long MEMBER_ID = 20L;
    private static final Long ASSIGNMENT_ID = 30L;
    private static final int WEEK_NO = 3;

    // 목요일 23:59 마감, 일요일 23:59까지 지각
    private static final LocalDateTime DEADLINE = LocalDateTime.of(2026, 12, 17, 23, 59);
    private static final LocalDateTime LATE_DEADLINE = LocalDateTime.of(2026, 12, 20, 23, 59);
    private static final LocalDateTime BEFORE_DEADLINE = DEADLINE.minusHours(1);
    private static final LocalDateTime IN_LATE_PERIOD = DEADLINE.plusDays(1);
    private static final LocalDateTime AFTER_LATE_DEADLINE = LATE_DEADLINE.plusMinutes(1);

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private StudySessionRepository studySessionRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private SubmissionService submissionService;

    private Study study;
    private Member member;
    private Assignment assignment;
    private SubmissionContent content;

    @BeforeEach
    void setUp() {
        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        ReflectionTestUtils.setField(leader, "id", LEADER_ID);
        study = new Study(leader, "UI 디자인 입문 8주", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        member = createMember(MEMBER_ID, "김팀원");
        assignment = Assignment.publish(study, WEEK_NO);
        ReflectionTestUtils.setField(assignment, "id", ASSIGNMENT_ID);

        content = new SubmissionContent(
                "https://figma.com/board", null, List.of(1, 3), Difficulty.HARD, TimeSpent.MORE
        );
    }

    @Test
    void 마감_전이면_처음_제출할_수_있다() {
        givenSubmitTarget(LATE_DEADLINE);
        when(submissionRepository.findByAssignmentIdAndMemberId(ASSIGNMENT_ID, MEMBER_ID))
                .thenReturn(Optional.empty());
        when(submissionRepository.save(any(Submission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MySubmissionResponse response = submissionService.submit(MEMBER_ID, WEEK_NO, content, BEFORE_DEADLINE);

        assertEquals(SubmissionStatus.SUBMITTED, response.status());
        assertEquals(List.of(1, 3), response.checkedCriteria());
        assertEquals(BEFORE_DEADLINE, response.submittedAt());
    }

    @Test
    void 마감_전이면_이미_낸_제출물을_덮어쓴다() {
        givenSubmitTarget(LATE_DEADLINE);
        Submission existing = Submission.of(assignment, member, content, BEFORE_DEADLINE.minusDays(1));
        when(submissionRepository.findByAssignmentIdAndMemberId(ASSIGNMENT_ID, MEMBER_ID))
                .thenReturn(Optional.of(existing));

        SubmissionContent changed = new SubmissionContent(
                "https://notion.so/new", "https://example.com", List.of(2), null, null
        );
        submissionService.submit(MEMBER_ID, WEEK_NO, changed, BEFORE_DEADLINE);

        assertEquals("https://notion.so/new", existing.getMainLink());
        assertEquals(List.of(2), existing.getCheckedCriteria());
        assertEquals(BEFORE_DEADLINE, existing.getSubmittedAt());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void 지각_기간에_처음_내면_지각으로_제출된다() {
        givenSubmitTarget(LATE_DEADLINE);
        when(submissionRepository.findByAssignmentIdAndMemberId(ASSIGNMENT_ID, MEMBER_ID))
                .thenReturn(Optional.empty());
        when(submissionRepository.save(any(Submission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MySubmissionResponse response = submissionService.submit(MEMBER_ID, WEEK_NO, content, IN_LATE_PERIOD);

        assertEquals(SubmissionStatus.LATE, response.status());
    }

    @Test
    void 지각_기간에는_이미_낸_제출물을_고칠_수_없다() {
        givenSubmitTarget(LATE_DEADLINE);
        when(submissionRepository.findByAssignmentIdAndMemberId(ASSIGNMENT_ID, MEMBER_ID))
                .thenReturn(Optional.of(Submission.of(assignment, member, content, BEFORE_DEADLINE)));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.submit(MEMBER_ID, WEEK_NO, content, IN_LATE_PERIOD)
        );

        assertEquals(ErrorCode.SUBMISSION_LOCKED, e.getErrorCode());
    }

    @Test
    void 지각_마감이_지나면_제출할_수_없다() {
        givenSubmitTarget(LATE_DEADLINE);

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.submit(MEMBER_ID, WEEK_NO, content, AFTER_LATE_DEADLINE)
        );

        assertEquals(ErrorCode.SUBMISSION_CLOSED, e.getErrorCode());
    }

    @Test
    void 지각을_안_받으면_마감_후_바로_제출할_수_없다() {
        givenSubmitTarget(null);

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.submit(MEMBER_ID, WEEK_NO, content, IN_LATE_PERIOD)
        );

        assertEquals(ErrorCode.SUBMISSION_CLOSED, e.getErrorCode());
    }

    @Test
    void 공개되지_않은_주차에는_제출할_수_없다() {
        when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
        when(assignmentRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO)).thenReturn(Optional.empty());

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.submit(MEMBER_ID, WEEK_NO, content, BEFORE_DEADLINE)
        );

        assertEquals(ErrorCode.ASSIGNMENT_NOT_FOUND, e.getErrorCode());
        verifyNoInteractions(submissionRepository);
    }

    @Test
    void 같은_기준_번호를_두_번_체크하면_400이다() {
        SubmissionContent duplicated = new SubmissionContent(
                "https://figma.com/board", null, List.of(1, 1), null, null
        );

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.submit(MEMBER_ID, WEEK_NO, duplicated, BEFORE_DEADLINE)
        );

        assertEquals(ErrorCode.INVALID_REQUEST, e.getErrorCode());
    }

    @Test
    void 스터디장은_안_낸_사람까지_전원의_제출_현황을_본다() {
        Member onTime = createMember(21L, "제때");
        Member late = createMember(22L, "지각");
        Member none = createMember(23L, "미제출");
        givenOwnedStudy();
        when(memberRepository.findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of(onTime, late, none));
        when(assignmentRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO)).thenReturn(Optional.of(assignment));
        when(studySessionRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO))
                .thenReturn(Optional.of(StudySession.of(study, WEEK_NO, DEADLINE, LATE_DEADLINE)));
        when(submissionRepository.findAllByAssignmentId(ASSIGNMENT_ID)).thenReturn(List.of(
                Submission.of(assignment, onTime, content, BEFORE_DEADLINE),
                Submission.of(assignment, late, content, IN_LATE_PERIOD)
        ));

        List<MemberSubmissionResponse> result = submissionService.getWeekSubmissions(LEADER_ID, STUDY_ID, WEEK_NO);

        assertEquals(3, result.size());
        assertEquals(SubmissionStatus.SUBMITTED, result.get(0).status());
        assertEquals(SubmissionStatus.LATE, result.get(1).status());
        assertEquals(SubmissionStatus.NOT_SUBMITTED, result.get(2).status());
        assertNull(result.get(2).mainLink());
    }

    @Test
    void 공개_전_주차는_전원_미제출로_보인다() {
        givenOwnedStudy();
        when(memberRepository.findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of(member));
        when(assignmentRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO)).thenReturn(Optional.empty());

        List<MemberSubmissionResponse> result = submissionService.getWeekSubmissions(LEADER_ID, STUDY_ID, WEEK_NO);

        assertEquals(SubmissionStatus.NOT_SUBMITTED, result.get(0).status());
        verifyNoInteractions(submissionRepository);
    }

    @Test
    void 코멘트를_남기면_내용과_시각이_저장된다() {
        givenOwnedStudy();
        Submission submission = Submission.of(assignment, member, content, BEFORE_DEADLINE);
        when(submissionRepository.findByIdAndAssignmentStudyId(5L, STUDY_ID)).thenReturn(Optional.of(submission));

        submissionService.writeComment(LEADER_ID, STUDY_ID, 5L, "근거가 좋아요", IN_LATE_PERIOD);

        assertEquals("근거가 좋아요", submission.getComment());
        assertEquals(IN_LATE_PERIOD, submission.getCommentedAt());
    }

    @Test
    void 다른_스터디의_제출물에는_코멘트할_수_없다() {
        givenOwnedStudy();
        when(submissionRepository.findByIdAndAssignmentStudyId(5L, STUDY_ID)).thenReturn(Optional.empty());

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.writeComment(LEADER_ID, STUDY_ID, 5L, "코멘트", IN_LATE_PERIOD)
        );

        assertEquals(ErrorCode.SUBMISSION_NOT_FOUND, e.getErrorCode());
    }

    @Test
    void 남의_스터디면_제출_현황을_볼_수_없다() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> submissionService.getWeekSubmissions(99L, STUDY_ID, WEEK_NO)
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, e.getErrorCode());
    }

    private Member createMember(Long id, String name) {
        Member created = Member.createPinMember(study, "pin-hash");
        created.join(name);
        ReflectionTestUtils.setField(created, "id", id);
        return created;
    }

    private void givenOwnedStudy() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
    }

    private void givenSubmitTarget(LocalDateTime lateDeadline) {
        when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
        when(assignmentRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO)).thenReturn(Optional.of(assignment));
        when(studySessionRepository.findByStudyIdAndWeekNo(STUDY_ID, WEEK_NO))
                .thenReturn(Optional.of(StudySession.of(study, WEEK_NO, DEADLINE, lateDeadline)));
    }
}
