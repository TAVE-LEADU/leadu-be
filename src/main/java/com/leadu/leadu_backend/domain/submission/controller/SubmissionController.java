package com.leadu.leadu_backend.domain.submission.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentMemberId;
import com.leadu.leadu_backend.domain.submission.dto.MemberSubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.MySubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionCommentRequest;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionCommentResponse;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionRequest;
import com.leadu.leadu_backend.domain.submission.dto.ThisWeekResponse;
import com.leadu.leadu_backend.domain.submission.service.SubmissionService;
import com.leadu.leadu_backend.domain.submission.service.ThisWeekService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;
    private final ThisWeekService thisWeekService;

    // 스터디원 홈의 이번 주 과제 정보
    @GetMapping("/members/me/this-week")
    public ApiResponse<ThisWeekResponse> getThisWeek(@CurrentMemberId Long memberId) {
        return ApiResponse.ok(thisWeekService.getThisWeek(memberId));
    }

    // 스터디원 과제 제출 (같은 주차는 덮어쓰기)
    @PutMapping("/members/me/weeks/{weekNo}/submission")
    public ApiResponse<MySubmissionResponse> submit(
            @CurrentMemberId Long memberId,
            @PathVariable int weekNo,
            @Valid @RequestBody SubmissionRequest request
    ) {
        return ApiResponse.ok(submissionService.submit(memberId, weekNo, request.toContent()));
    }

    // 스터디장용 주차별 전원 제출 현황 (미제출 포함)
    @GetMapping("/studies/{studyId}/weeks/{weekNo}/submissions")
    public ApiResponse<List<MemberSubmissionResponse>> getWeekSubmissions(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId,
            @PathVariable int weekNo
    ) {
        return ApiResponse.ok(submissionService.getWeekSubmissions(leaderId, studyId, weekNo));
    }

    // 스터디장 한 줄 코멘트
    @PutMapping("/studies/{studyId}/submissions/{submissionId}/comment")
    public ApiResponse<SubmissionCommentResponse> writeComment(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId,
            @PathVariable Long submissionId,
            @Valid @RequestBody SubmissionCommentRequest request
    ) {
        return ApiResponse.ok(submissionService.writeComment(leaderId, studyId, submissionId, request.comment()));
    }
}
