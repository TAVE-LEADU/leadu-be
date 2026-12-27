package com.leadu.leadu_backend.domain.study.dto;

import java.util.UUID;

public record StudyPlanGenerationAcceptedResponse(
        UUID generationId,
        StudyPlanGenerationResponse.Status status
) {
}
