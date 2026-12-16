package com.leadu.leadu_backend.domain.leader.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.leader.dto.LeaderResponse;
import com.leadu.leadu_backend.domain.leader.service.LeaderService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leaders")
@RequiredArgsConstructor
public class LeaderController {

    private final LeaderService leaderService;

    @GetMapping("/me")
    public ApiResponse<LeaderResponse> getMyInfo(
            @CurrentLeaderId Long leaderId
    ) {
        return ApiResponse.ok(leaderService.getMyInfo(leaderId));
    }
}