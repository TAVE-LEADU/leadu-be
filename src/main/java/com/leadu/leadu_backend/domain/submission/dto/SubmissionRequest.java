package com.leadu.leadu_backend.domain.submission.dto;

import com.leadu.leadu_backend.domain.submission.entity.Difficulty;
import com.leadu.leadu_backend.domain.submission.entity.SubmissionContent;
import com.leadu.leadu_backend.domain.submission.entity.TimeSpent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SubmissionRequest(
        @NotBlank @Size(max = 2048) String mainLink,
        @Size(max = 2048) String optionalLink,
        List<@NotNull @Positive Integer> checkedCriteria,
        Difficulty difficulty,
        TimeSpent timeSpent
) {
    public SubmissionContent toContent() {
        return new SubmissionContent(
                mainLink,
                optionalLink,
                checkedCriteria == null ? List.of() : checkedCriteria,
                difficulty,
                timeSpent
        );
    }
}
