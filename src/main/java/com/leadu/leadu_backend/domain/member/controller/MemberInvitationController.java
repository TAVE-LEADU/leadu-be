package com.leadu.leadu_backend.domain.member.controller;

import com.leadu.leadu_backend.domain.member.dto.MemberInvitationResponse;
import com.leadu.leadu_backend.domain.member.service.MemberInvitationService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invitations")
@RequiredArgsConstructor
public class MemberInvitationController {

    private final MemberInvitationService memberInvitationService;

    // 로그인 전 초대 화면에 표시할 스터디 정보 조회
    @GetMapping("/{inviteCode}")
    public ApiResponse<MemberInvitationResponse> getInvitationInfo(
            @PathVariable String inviteCode
    ) {
        return ApiResponse.ok(
                memberInvitationService.getInvitationInfo(inviteCode)
        );
    }
}