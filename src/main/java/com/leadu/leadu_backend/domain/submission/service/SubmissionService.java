package com.leadu.leadu_backend.domain.submission.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.session.entity.StudySession;
import com.leadu.leadu_backend.domain.session.repository.StudySessionRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.domain.submission.dto.MemberSubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.MySubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionCommentResponse;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.entity.SubmissionContent;
import com.leadu.leadu_backend.domain.submission.repository.SubmissionRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final StudySessionRepository studySessionRepository;
    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;

    // 스터디원 과제 제출 (마감 전엔 덮어쓰기, 지각 기간엔 첫 제출만)
    @Transactional
    public MySubmissionResponse submit(Long memberId, int weekNo, SubmissionContent content) {
        return submit(memberId, weekNo, content, LocalDateTime.now(SEOUL));
    }

    // 테스트에서 현재 시각을 넣기 위한 오버로드
    @Transactional
    MySubmissionResponse submit(Long memberId, int weekNo, SubmissionContent content, LocalDateTime now) {
        validateCriteria(content.checkedCriteria());

        // 스터디는 토큰의 스터디원 정보로 찾음
        Member member = getActiveMember(memberId);
        Long studyId = member.getStudy().getId();

        // 공개된 과제 + 휴강하지 않은 회차여야 제출 가능
        Assignment assignment = assignmentRepository.findByStudyIdAndWeekNo(studyId, weekNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.ASSIGNMENT_NOT_FOUND));
        StudySession session = studySessionRepository.findByStudyIdAndWeekNo(studyId, weekNo)
                .filter(s -> !s.isCancelled())
                .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));

        Optional<Submission> existing = submissionRepository.findByAssignmentIdAndMemberId(assignment.getId(), memberId);
        Submission submission;

        if (!now.isAfter(session.getDeadlineAt())) {
            // 마감 전: 처음 내거나 덮어쓰기
            submission = existing
                    .map(s -> {
                        s.update(content, now);
                        return s;
                    })
                    .orElseGet(() -> submissionRepository.save(Submission.of(assignment, member, content, now)));
        } else if (session.getLateDeadlineAt() != null && !now.isAfter(session.getLateDeadlineAt())) {
            // 지각 기간: 처음 내는 것만 가능
            if (existing.isPresent()) {
                throw new BusinessException(ErrorCode.SUBMISSION_LOCKED);
            }
            submission = submissionRepository.save(Submission.of(assignment, member, content, now));
        } else {
            // 지각 마감까지 지났거나 지각을 안 받는 스터디
            throw new BusinessException(ErrorCode.SUBMISSION_CLOSED);
        }

        return MySubmissionResponse.of(submission, session.getDeadlineAt());
    }

    // 안 낸 사람까지 스터디 전원의 그 주 제출 현황
    @Transactional(readOnly = true)
    public List<MemberSubmissionResponse> getWeekSubmissions(Long leaderId, Long studyId, int weekNo) {
        getOwnedStudy(leaderId, studyId);

        List<Member> members = memberRepository.findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(studyId);
        Optional<Assignment> assignment = assignmentRepository.findByStudyIdAndWeekNo(studyId, weekNo);

        // 아직 공개 안 한 주차면 전원 미제출
        if (assignment.isEmpty()) {
            return members.stream()
                    .map(member -> MemberSubmissionResponse.of(member, null, null))
                    .toList();
        }

        LocalDateTime deadlineAt = studySessionRepository.findByStudyIdAndWeekNo(studyId, weekNo)
                .map(StudySession::getDeadlineAt)
                .orElse(null);
        // 제출물은 한 번에 조회해서 스터디원별로 매칭 (사람마다 쿼리 안 날림)
        Map<Long, Submission> submissionByMemberId = submissionRepository.findAllByAssignmentId(assignment.get().getId())
                .stream()
                .collect(Collectors.toMap(s -> s.getMember().getId(), Function.identity()));

        return members.stream()
                .map(member -> MemberSubmissionResponse.of(member, submissionByMemberId.get(member.getId()), deadlineAt))
                .toList();
    }

    // 스터디장 코멘트 작성
    @Transactional
    public SubmissionCommentResponse writeComment(Long leaderId, Long studyId, Long submissionId, String comment) {
        return writeComment(leaderId, studyId, submissionId, comment, LocalDateTime.now(SEOUL));
    }

    @Transactional
    SubmissionCommentResponse writeComment(
            Long leaderId, Long studyId, Long submissionId, String comment, LocalDateTime now
    ) {
        getOwnedStudy(leaderId, studyId);

        // 이 스터디 과제의 제출물이 아니면 404
        Submission submission = submissionRepository.findByIdAndAssignmentStudyId(submissionId, studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
        submission.writeComment(comment, now);

        return SubmissionCommentResponse.from(submission);
    }

    // 같은 번호를 두 번 체크할 수 없음
    private void validateCriteria(List<Integer> checkedCriteria) {
        if (new HashSet<>(checkedCriteria).size() != checkedCriteria.size()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
    }

    // 참여 중인 일반 스터디원만 제출 가능
    private Member getActiveMember(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(m -> m.getLeader() == null
                        && m.getJoinedAt() != null
                        && m.getRemovedAt() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN));
    }

    // 본인 스터디가 아니면 404
    private Study getOwnedStudy(Long leaderId, Long studyId) {
        return studyRepository.findById(studyId)
                .filter(study -> study.getLeader().getId().equals(leaderId))
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
    }
}
