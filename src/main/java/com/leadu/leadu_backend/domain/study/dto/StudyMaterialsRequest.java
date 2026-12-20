package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StudyMaterialsRequest (
        boolean hasMaterials,
        @NotNull
        List<@Valid StudyMaterialRequest> materials
) {
    public record StudyMaterialRequest(
            @NotBlank
            @Size(max = 100)
            String title,

            @Size(max = 2048)
            String link,

            String outline
    ) {
    }
}