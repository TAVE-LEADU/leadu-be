package com.leadu.leadu_backend.domain.member.dto;

public record MemberPinResponse(
        Long memberId,
        String pin
) {
}