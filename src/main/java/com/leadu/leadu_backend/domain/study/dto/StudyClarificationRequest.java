package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record StudyClarificationRequest(
        @NotNull
        @Valid
        StudyBasicInfoRequest basicInfo,

        @NotNull
        @Valid
        StudyMaterialsRequest materials
) {
}