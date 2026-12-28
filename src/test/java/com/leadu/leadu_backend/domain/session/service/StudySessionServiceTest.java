package com.leadu.leadu_backend.domain.session.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.session.dto.SessionCancelResponse;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudySessionServiceTest {

    private static final Long LEADER_ID = 1L;
    private static final Long STUDY_ID = 10L;
    private static final LocalDateTime FIRST_DEADLINE = LocalDateTime.of(2026, 12, 3, 23, 59);
    private static final LocalDateTime FIRST_LATE_DEADLINE = LocalDateTime.of(2026, 12, 6, 23, 59);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 12, 0);

    @Mock
    private StudySessionRepository studySessionRepository;

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private StudySessionService studySessionService;

    private Study study;
    private List<StudySession> sessions;

    @BeforeEach
    void setUp() {
        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        ReflectionTestUtils.setField(leader, "id", LEADER_ID);
        study = new Study(leader, "UI 디자인 입문 8주", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);

        // 8주, 매주 목요일 23:59 마감, 일요일 23:59까지 지각
        sessions = new ArrayList<>();
        for (int week = 1; week <= 8; week++) {
            StudySession session = StudySession.of(
                    study, week, FIRST_DEADLINE.plusWeeks(week - 1), FIRST_LATE_DEADLINE.plusWeeks(week - 1)
            );
            ReflectionTestUtils.setField(session, "id", (long) week);
            sessions.add(session);
        }
    }

    @Test
    void 시작일_다음_마감_요일부터_한_주씩_회차를_만든다() {
        // 2026-12-01은 화요일
        studySessionService.createSessions(
                study, 3, LocalDate.of(2026, 12, 1), DayOfWeek.THURSDAY, LocalTime.of(23, 59), null
        );

        List<StudySession> created = captureCreated();
        assertEquals(3, created.size());
        assertEquals(LocalDateTime.of(2026, 12, 3, 23, 59), created.get(0).getDeadlineAt());
        assertEquals(LocalDateTime.of(2026, 12, 17, 23, 59), created.get(2).getDeadlineAt());
        assertEquals(3, created.get(2).getWeekNo());
    }

    @Test
    void 지각_요일을_고르면_마감_다음_그_요일_23시59분이_지각_마감이다() {
        // 목요일 마감 + 일요일 지각
        studySessionService.createSessions(
                study, 2, LocalDate.of(2026, 12, 1), DayOfWeek.THURSDAY, LocalTime.of(18, 0), DayOfWeek.SUNDAY
        );

        List<StudySession> created = captureCreated();
        assertEquals(LocalDateTime.of(2026, 12, 6, 23, 59), created.get(0).getLateDeadlineAt());
        assertEquals(LocalDateTime.of(2026, 12, 13, 23, 59), created.get(1).getLateDeadlineAt());
    }

    @Test
    void 지각_요일이_없으면_지각_마감도_없다() {
        studySessionService.createSessions(
                study, 1, LocalDate.of(2026, 12, 1), DayOfWeek.THURSDAY, LocalTime.of(23, 59), null
        );

        assertNull(captureCreated().get(0).getLateDeadlineAt());
    }

    @Test
    void 휴강하면_뒤_주차가_한_주씩_밀리고_끝에_한_줄이_생긴다() {
        givenSessions();
        StudySession week3 = sessions.get(2);

        SessionCancelResponse response =
                studySessionService.cancel(LEADER_ID, STUDY_ID, 3L, false, NOW);

        assertTrue(week3.isCancelled());
        assertNull(week3.getWeekNo());
        assertEquals(3, sessions.get(3).getWeekNo());
        assertEquals(7, sessions.get(7).getWeekNo());

        ArgumentCaptor<StudySession> captor = ArgumentCaptor.forClass(StudySession.class);
        verify(studySessionRepository).save(captor.capture());
        assertEquals(8, captor.getValue().getWeekNo());
        assertEquals(FIRST_DEADLINE.plusWeeks(8), captor.getValue().getDeadlineAt());
        assertEquals(FIRST_LATE_DEADLINE.plusWeeks(8), captor.getValue().getLateDeadlineAt());

        assertEquals(1, response.cancelCount());
        assertEquals(LocalDate.of(2026, 12, 17), response.shiftFrom());
        assertEquals(LocalDate.of(2027, 1, 21), response.endDateBefore());
        assertEquals(LocalDate.of(2027, 1, 28), response.endDateAfter());
    }

    @Test
    void 미리보기는_결과만_주고_아무것도_바꾸지_않는다() {
        givenSessions();

        SessionCancelResponse response =
                studySessionService.cancel(LEADER_ID, STUDY_ID, 3L, true, NOW);

        assertFalse(sessions.get(2).isCancelled());
        assertEquals(3, sessions.get(2).getWeekNo());
        assertEquals(4, sessions.get(3).getWeekNo());
        verify(studySessionRepository, never()).save(any());
        assertEquals(LocalDate.of(2027, 1, 28), response.endDateAfter());
    }

    @Test
    void 두_번째_휴강이면_휴강_횟수가_2다() {
        givenSessions();
        studySessionService.cancel(LEADER_ID, STUDY_ID, 3L, false, NOW);

        SessionCancelResponse response =
                studySessionService.cancel(LEADER_ID, STUDY_ID, 4L, true, NOW);

        assertEquals(2, response.cancelCount());
    }

    @Test
    void 마감이_지난_주는_휴강할_수_없다() {
        givenStudy();
        when(studySessionRepository.findByIdAndStudyId(1L, STUDY_ID))
                .thenReturn(Optional.of(sessions.get(0)));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> studySessionService.cancel(LEADER_ID, STUDY_ID, 1L, false, NOW)
        );

        assertEquals(ErrorCode.SESSION_ALREADY_ENDED, e.getErrorCode());
    }

    @Test
    void 이미_휴강한_주는_다시_휴강할_수_없다() {
        givenStudy();
        sessions.get(2).cancel();
        when(studySessionRepository.findByIdAndStudyId(3L, STUDY_ID))
                .thenReturn(Optional.of(sessions.get(2)));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> studySessionService.cancel(LEADER_ID, STUDY_ID, 3L, false, NOW)
        );

        assertEquals(ErrorCode.SESSION_ALREADY_CANCELLED, e.getErrorCode());
    }

    @Test
    void 다른_스터디장의_스터디면_404로_응답한다() {
        givenStudy();

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> studySessionService.cancel(99L, STUDY_ID, 3L, false, NOW)
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, e.getErrorCode());
        verifyNoInteractions(studySessionRepository);
    }

    private List<StudySession> captureCreated() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StudySession>> captor = ArgumentCaptor.forClass(List.class);
        verify(studySessionRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private void givenStudy() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
    }

    private void givenSessions() {
        givenStudy();
        when(studySessionRepository.findByIdAndStudyId(any(), eq(STUDY_ID)))
                .thenAnswer(invocation -> sessions.stream()
                        .filter(session -> session.getId().equals(invocation.getArgument(0)))
                        .findFirst());
        when(studySessionRepository.findByStudyIdOrderByDeadlineAt(STUDY_ID)).thenReturn(sessions);
    }
}
