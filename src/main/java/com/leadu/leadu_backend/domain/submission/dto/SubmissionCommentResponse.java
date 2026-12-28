package com.leadu.leadu_backend.domain.submission.dto;

import com.leadu.leadu_backend.domain.submission.entity.Submission;

import java.time.LocalDateTime;

public record SubmissionCommentResponse(
        Long submissionId,
        String comment,
        LocalDateTime commentedAt
) {
    public static SubmissionCommentResponse from(Submission submission) {
        return new SubmissionCommentResponse(
                submission.getId(),
                submission.getComment(),
                submission.getCommentedAt()
        );
    }
}
