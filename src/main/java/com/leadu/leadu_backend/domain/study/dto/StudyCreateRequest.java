package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record StudyCreateRequest(
        @NotNull @Valid
        StudyBasicInfoRequest basicInfo,

        @NotNull @Valid
        StudyMaterialsRequest materials,

        @NotNull
        List<@NotNull @Valid ClarificationAnswer> clarificationAnswers
) {
    public record ClarificationAnswer(
            @NotBlank String key,
            @NotBlank String answer
    ) {
    }
}