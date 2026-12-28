package com.leadu.leadu_backend.domain.submission.dto;

import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.submission.entity.Difficulty;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.entity.TimeSpent;

import java.time.LocalDateTime;
import java.util.List;

// 스터디장 화면의 팀원 한 명 제출 현황 (안 냈으면 제출 내용은 비어 있음)
public record MemberSubmissionResponse(
        Long memberId,
        String memberName,
        SubmissionStatus status,
        Long submissionId,
        LocalDateTime submittedAt,
        String mainLink,
        String optionalLink,
        List<Integer> checkedCriteria,
        Difficulty difficulty,
        TimeSpent timeSpent,
        String comment,
        LocalDateTime commentedAt
) {
    public static MemberSubmissionResponse of(Member member, Submission submission, LocalDateTime deadlineAt) {
        if (submission == null) {
            return new MemberSubmissionResponse(
                    member.getId(), member.getName(), SubmissionStatus.NOT_SUBMITTED,
                    null, null, null, null, List.of(), null, null, null, null
            );
        }

        return new MemberSubmissionResponse(
                member.getId(),
                member.getName(),
                SubmissionStatus.of(submission, deadlineAt),
                submission.getId(),
                submission.getSubmittedAt(),
                submission.getMainLink(),
                submission.getOptionalLink(),
                submission.getCheckedCriteria(),
                submission.getDifficulty(),
                submission.getTimeSpent(),
                submission.getComment(),
                submission.getCommentedAt()
        );
    }
}
