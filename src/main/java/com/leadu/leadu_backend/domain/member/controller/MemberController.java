package com.leadu.leadu_backend.domain.member.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentMemberId;
import com.leadu.leadu_backend.domain.member.dto.MemberListItemResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.service.MemberQueryService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MemberController {

    private final MemberQueryService memberQueryService;

    @GetMapping("/members/me")
    public ApiResponse<MemberMeResponse> getMyInfo(
            @CurrentMemberId Long memberId
    ) {
        return ApiResponse.ok(memberQueryService.getMyInfo(memberId));
    }

    @GetMapping("/studies/{studyId}/members")
    public ApiResponse<List<MemberListItemResponse>> getMembers(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId
    ) {
        return ApiResponse.ok(
                memberQueryService.getMembers(leaderId, studyId)
        );
    }
}