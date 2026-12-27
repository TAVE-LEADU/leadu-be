package com.leadu.leadu_backend.domain.member.dto;

// PIN 인증 성공 후 토큰 발급에 필요한 정보
public record MemberPinAuthResult(
        Long memberId,
        int authVersion
) {
}
