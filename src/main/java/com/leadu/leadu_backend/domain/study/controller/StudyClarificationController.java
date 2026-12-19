package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.study.dto.StudyClarificationRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyClarificationResponse;
import com.leadu.leadu_backend.domain.study.service.StudyClarificationService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/studies")
@RequiredArgsConstructor
public class StudyClarificationController {

    private final StudyClarificationService studyClarificationService;

    @PostMapping("/clarification")
    public ApiResponse<StudyClarificationResponse> generateQuestions(
            @Valid @RequestBody StudyClarificationRequest request
    ) {
        return ApiResponse.ok(
                studyClarificationService.generateQuestions(request)
        );
    }
}