package com.leadu.leadu_backend.domain.study.dto;

import java.util.UUID;

public record StudyPlanGenerationResponse(
        UUID generationId,
        Status status,
        StudyPlanPreviewResponse preview,
        Failure failure
) {
    public enum Status {
        PENDING,
        RUNNING,
        SUCCEEDED,
        FAILED
    }

    public record Failure(
            String code,
            String message
    ) {
    }
}