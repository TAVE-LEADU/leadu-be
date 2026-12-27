package com.leadu.leadu_backend.domain.session.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.session.dto.SessionCancelResponse;
import com.leadu.leadu_backend.domain.session.dto.SessionResponse;
import com.leadu.leadu_backend.domain.session.service.StudySessionService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/studies/{studyId}/sessions")
public class StudySessionController {

    private final StudySessionService studySessionService;

    @GetMapping
    public ApiResponse<List<SessionResponse>> getSessions(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId
    ) {
        return ApiResponse.ok(studySessionService.getSessions(leaderId, studyId));
    }

    // preview가 빠지면 400 (실수로 바로 휴강되는 것 방지)
    @PostMapping("/{sessionId}/cancel")
    public ApiResponse<SessionCancelResponse> cancel(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId,
            @PathVariable Long sessionId,
            @RequestParam boolean preview
    ) {
        return ApiResponse.ok(studySessionService.cancel(leaderId, studyId, sessionId, preview));
    }
}
