package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateResponse;
import com.leadu.leadu_backend.domain.study.service.StudyCreateService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyCreateController {

    private final StudyCreateService studyCreateService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<StudyCreateResponse> create(
            @CurrentLeaderId Long leaderId,
            @Valid @RequestBody StudyCreateRequest request
    ) {
        return ApiResponse.ok(
                studyCreateService.create(leaderId, request)
        );
    }
}