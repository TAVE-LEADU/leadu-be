package com.leadu.leadu_backend.domain.submission.dto;

import com.leadu.leadu_backend.domain.submission.entity.Submission;

import java.time.LocalDateTime;

public enum SubmissionStatus {
    SUBMITTED,
    LATE,
    NOT_SUBMITTED;

    // 마감 안에 냈으면 SUBMITTED, 지나서 냈으면 LATE (회차가 없으면 마감 비교 없이 SUBMITTED)
    public static SubmissionStatus of(Submission submission, LocalDateTime deadlineAt) {
        if (submission == null) {
            return NOT_SUBMITTED;
        }
        if (deadlineAt != null && submission.getSubmittedAt().isAfter(deadlineAt)) {
            return LATE;
        }
        return SUBMITTED;
    }
}
