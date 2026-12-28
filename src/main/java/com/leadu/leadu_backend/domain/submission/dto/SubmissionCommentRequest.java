package com.leadu.leadu_backend.domain.submission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmissionCommentRequest(
        @NotBlank @Size(max = 200) String comment
) {
}
