package com.leadu.leadu_backend.domain.session.service;

import com.leadu.leadu_backend.domain.session.dto.SessionCancelResponse;
import com.leadu.leadu_backend.domain.session.dto.SessionResponse;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StudySessionService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final StudySessionRepository studySessionRepository;
    private final StudyRepository studyRepository;

    // 스터디 시작 시 호출. 시작일 다음 마감 요일부터 한 주씩
    @Transactional
    public void createSessions(Study study, int weeks, LocalDate startDate, DayOfWeek dueDay, LocalTime dueTime) {
        LocalDate firstDue = startDate.with(TemporalAdjusters.next(dueDay));
        List<StudySession> sessions = new ArrayList<>();

        for (int week = 1; week <= weeks; week++) {
            LocalDateTime deadline = LocalDateTime.of(firstDue.plusWeeks(week - 1), dueTime);
            sessions.add(StudySession.of(study, week, deadline));
        }

        studySessionRepository.saveAll(sessions);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> getSessions(Long leaderId, Long studyId) {
        getOwnedStudy(leaderId, studyId);

        return studySessionRepository.findByStudyIdOrderByDeadlineAt(studyId).stream()
                .map(SessionResponse::from)
                .toList();
    }

    @Transactional
    public SessionCancelResponse cancel(Long leaderId, Long studyId, Long sessionId, boolean preview) {
        return cancel(leaderId, studyId, sessionId, preview, LocalDateTime.now(SEOUL));
    }

    @Transactional
    SessionCancelResponse cancel(Long leaderId, Long studyId, Long sessionId, boolean preview, LocalDateTime now) {
        Study study = getOwnedStudy(leaderId, studyId);

        StudySession target = studySessionRepository.findByIdAndStudyId(sessionId, studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));

        if (target.isCancelled()) {
            throw new BusinessException(ErrorCode.SESSION_ALREADY_CANCELLED);
        }
        if (now.isAfter(target.getDeadlineAt())) {
            throw new BusinessException(ErrorCode.SESSION_ALREADY_ENDED);
        }

        List<StudySession> sessions = studySessionRepository.findByStudyIdOrderByDeadlineAt(studyId);
        List<StudySession> shifting = sessions.stream()
                .filter(session -> !session.isCancelled())
                .filter(session -> !session.getDeadlineAt().isBefore(target.getDeadlineAt()))
                .toList();

        StudySession last = shifting.get(shifting.size() - 1);
        Integer lastWeekNo = last.getWeekNo();
        LocalDateTime newDeadline = last.getDeadlineAt().plusWeeks(1);
        int cancelCount = (int) sessions.stream().filter(StudySession::isCancelled).count() + 1;

        SessionCancelResponse response = new SessionCancelResponse(
                cancelCount,
                target.getDeadlineAt().toLocalDate(),
                last.getDeadlineAt().toLocalDate(),
                newDeadline.toLocalDate()
        );

        // 미리보기는 엔티티를 건드리지 않음 (건드리면 트랜잭션 끝에 저장됨)
        if (preview) {
            return response;
        }

        // 뒤 주들이 앞 주의 주차를 한 칸씩 물려받음
        for (int i = shifting.size() - 1; i > 0; i--) {
            shifting.get(i).changeWeek(shifting.get(i - 1).getWeekNo());
        }
        studySessionRepository.save(StudySession.of(study, lastWeekNo, newDeadline));
        target.cancel();

        return response;
    }

    // 본인 스터디가 아니면 404
    private Study getOwnedStudy(Long leaderId, Long studyId) {
        return studyRepository.findById(studyId)
                .filter(study -> study.getLeader().getId().equals(leaderId))
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
    }
}
