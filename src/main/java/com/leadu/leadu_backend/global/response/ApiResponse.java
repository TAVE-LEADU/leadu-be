package com.leadu.leadu_backend.global.response;

/**
 * API 공통 성공 응답.
 */
public record ApiResponse<T>(T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(data);
    }
}