package com.leadu.leadu_backend.domain.leader.dto;

public record LeaderResponse(
        Long id,
        String name,
        String email
) {
}