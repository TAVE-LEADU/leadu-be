package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record StudyMaterialsRequest (
        boolean hasMaterials,
        @NotNull
        List<@Valid StudyMaterialRequest> materials
) {
    public record StudyMaterialRequest(
            @NotBlank
            String title,
            String link,
            String outline
    ) {
    }
}