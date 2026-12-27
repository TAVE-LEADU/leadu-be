package com.leadu.leadu_backend.domain.member.dto;

public record MemberMeResponse(
        Long memberId,
        String name,
        Long studyId,
        String studyName
) {
}
