package com.leadu.leadu_backend.domain.member.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentMemberId;
import com.leadu.leadu_backend.domain.member.dto.MemberListItemResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberPinResponse;
import com.leadu.leadu_backend.domain.member.service.MemberQueryService;
import com.leadu.leadu_backend.domain.member.service.MemberService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MemberController {

    private final MemberQueryService memberQueryService;
    private final MemberService memberService;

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

    @PostMapping("/studies/{studyId}/members/{memberId}/pin")
    public ResponseEntity<ApiResponse<MemberPinResponse>> reissuePin(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId,
            @PathVariable Long memberId
    ) {
        MemberPinResponse response = memberService.reissuePin(leaderId, studyId, memberId);

        // 원본 PIN이 포함된 응답의 캐싱 방지
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok(response));
    }
}