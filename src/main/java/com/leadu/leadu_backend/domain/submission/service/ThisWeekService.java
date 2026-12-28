package com.leadu.leadu_backend.domain.submission.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.submission.dto.MySubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.ThisWeekResponse;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.repository.SubmissionRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ThisWeekService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final StudySessionRepository studySessionRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final MemberRepository memberRepository;

    // 스터디원 홈의 이번 주 과제 정보
    @Transactional(readOnly = true)
    public ThisWeekResponse getThisWeek(Long memberId) {
        return getThisWeek(memberId, LocalDateTime.now(SEOUL));
    }

    // 테스트에서 현재 시각을 넣기 위한 오버로드
    @Transactional(readOnly = true)
    ThisWeekResponse getThisWeek(Long memberId, LocalDateTime now) {
        Member member = getActiveMember(memberId);
        Long studyId = member.getStudy().getId();

        // 휴강한 주는 빼고 마감 순서대로
        List<StudySession> sessions = studySessionRepository.findByStudyIdOrderByDeadlineAt(studyId).stream()
                .filter(session -> !session.isCancelled())
                .toList();
        if (sessions.isEmpty()) {
            throw new BusinessException(ErrorCode.SESSION_NOT_FOUND);
        }

        int totalWeeks = sessions.size();
        int teamMemberCount = memberRepository.findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(studyId).size();

        Optional<StudySession> current = findCurrentWeek(sessions, now);
        if (current.isEmpty()) {
            return ThisWeekResponse.ended(totalWeeks, teamMemberCount);
        }

        StudySession session = current.get();
        int weekNo = session.getWeekNo();
        boolean late = now.isAfter(session.getDeadlineAt());

        Optional<Assignment> assignment = assignmentRepository.findByStudyIdAndWeekNo(studyId, weekNo);
        Optional<Submission> mySubmission = assignment.flatMap(
                a -> submissionRepository.findByAssignmentIdAndMemberId(a.getId(), memberId)
        );
        int teamSubmittedCount = assignment
                .map(a -> submissionRepository.countByAssignmentId(a.getId()))
                .orElse(0);

        // 마감 전이면 언제든, 지각 기간이면 아직 안 냈을 때만 제출 가능
        boolean submittable = assignment.isPresent() && (!late || mySubmission.isEmpty());

        return new ThisWeekResponse(
                weekNo,
                totalWeeks,
                totalWeeks - weekNo,
                session.getDeadlineAt(),
                session.getLateDeadlineAt(),
                assignment.isPresent(),
                submittable,
                late,
                teamSubmittedCount,
                teamMemberCount,
                mySubmission.map(s -> MySubmissionResponse.of(s, session.getDeadlineAt())).orElse(null),
                false
        );
    }

    // 이번 주 = 지각 마감(없으면 마감)이 아직 안 지난 첫 주
    private Optional<StudySession> findCurrentWeek(List<StudySession> sessions, LocalDateTime now) {
        return sessions.stream()
                .filter(session -> {
                    LocalDateTime end = session.getLateDeadlineAt() != null
                            ? session.getLateDeadlineAt()
                            : session.getDeadlineAt();
                    return !now.isAfter(end);
                })
                .findFirst();
    }

    // 참여 중인 일반 스터디원만 조회 가능
    private Member getActiveMember(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(m -> m.getLeader() == null
                        && m.getJoinedAt() != null
                        && m.getRemovedAt() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN));
    }
}
