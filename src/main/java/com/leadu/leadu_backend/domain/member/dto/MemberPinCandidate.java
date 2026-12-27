package com.leadu.leadu_backend.domain.member.dto;

// PIN 검증에 필요한 후보 Member 정보
public record MemberPinCandidate(
        Long memberId,
        String pinHash,
        int authVersion
) {
}
