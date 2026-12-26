package com.leadu.leadu_backend.domain.member.dto;

public record MemberInvitationResponse(
        Long studyId,
        String studyName,
        String leaderName
) {
}
