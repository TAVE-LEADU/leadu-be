package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationAcceptedResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.global.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.leadu.leadu_backend.domain.study.service.StudyPlanGenerationService;
import lombok.RequiredArgsConstructor;

import java.util.UUID;

@RestController
@RequestMapping("/api/studies/{studyId}/plan-generations")
@RequiredArgsConstructor
public class StudyPlanGenerationController {

    private final StudyPlanGenerationService studyPlanGenerationService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<StudyPlanGenerationAcceptedResponse> requestGeneration(
            @CurrentLeaderId Long leaderId,
            @PathVariable("studyId") Long studyId
    ) {
        return ApiResponse.ok(
                studyPlanGenerationService.requestGeneration(leaderId, studyId)
        );
    }

    @GetMapping("/{generationId}")
    public ApiResponse<StudyPlanGenerationResponse> getGeneration(
            @CurrentLeaderId Long leaderId,
            @PathVariable("studyId") Long studyId,
            @PathVariable("generationId") UUID generationId
    ) {
        return ApiResponse.ok(
                studyPlanGenerationService.getGeneration(leaderId, studyId, generationId)
        );
    }
}
