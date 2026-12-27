package com.leadu.leadu_backend.domain.member.dto;

import java.time.Instant;

public record MemberListItemResponse(
        Long memberId,
        String name,
        boolean leader,
        Instant joinedAt
) {
}
