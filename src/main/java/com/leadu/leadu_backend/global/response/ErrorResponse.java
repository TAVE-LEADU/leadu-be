package com.leadu.leadu_backend.global.response;

/**
 * API 공통 실패 응답.
 */
public record ErrorResponse(
        String code,
        String message
) {
}
