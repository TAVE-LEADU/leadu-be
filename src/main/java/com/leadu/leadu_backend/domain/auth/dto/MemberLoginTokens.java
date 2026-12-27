package com.leadu.leadu_backend.domain.auth.dto;

// 로그인 성공 후 발급된 토큰을 Controller에 전달
public record MemberLoginTokens(
        String accessToken,
        String refreshToken
) {
}