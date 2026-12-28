package com.leadu.leadu_backend.domain.submission.dto;

import com.leadu.leadu_backend.domain.submission.entity.Difficulty;
import com.leadu.leadu_backend.domain.submission.entity.Submission;
import com.leadu.leadu_backend.domain.submission.entity.TimeSpent;

import java.time.LocalDateTime;
import java.util.List;

public record MySubmissionResponse(
        Long submissionId,
        int weekNo,
        SubmissionStatus status,
        LocalDateTime submittedAt,
        String mainLink,
        String optionalLink,
        List<Integer> checkedCriteria,
        Difficulty difficulty,
        TimeSpent timeSpent,
        String comment,
        LocalDateTime commentedAt
) {
    public static MySubmissionResponse of(Submission submission, LocalDateTime deadlineAt) {
        return new MySubmissionResponse(
                submission.getId(),
                submission.getAssignment().getWeekNo(),
                SubmissionStatus.of(submission, deadlineAt),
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
