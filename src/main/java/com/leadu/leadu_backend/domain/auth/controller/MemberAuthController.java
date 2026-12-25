package com.leadu.leadu_backend.domain.auth.controller;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.dto.AccessTokenResponse;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginRequest;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginTokens;
import com.leadu.leadu_backend.domain.auth.service.MemberAuthService;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import com.leadu.leadu_backend.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/members/{inviteCode}")
@RequiredArgsConstructor
public class MemberAuthController {

    private final MemberAuthService memberAuthService;
    private final AuthProperties authProperties;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AccessTokenResponse>> login(
            @PathVariable String inviteCode,
            @Valid @RequestBody MemberLoginRequest request,
            @CookieValue(name = "memberRefreshToken", required = false)
            String oldRefreshToken,
            @RequestHeader(name = "Origin", required = false)
            String origin
    ) {
        validateOrigin(origin);

        MemberLoginTokens tokens = memberAuthService.login(
                inviteCode, request, oldRefreshToken
        );

        // 여러 스터디에 동시에 로그인할 수 있도록 쿠키 Path 구분
        ResponseCookie cookie = ResponseCookie
                .from("memberRefreshToken", tokens.refreshToken())
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite("Lax")
                .path("/api/auth/members/" + inviteCode)
                .maxAge(authProperties.refreshTokenExpiration())
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.ok(
                        new AccessTokenResponse(tokens.accessToken())
                ));
    }

    @PostMapping("/refresh")
    public ApiResponse<AccessTokenResponse> refresh(
            @PathVariable String inviteCode,
            @CookieValue(name = "memberRefreshToken", required = false)
            String refreshToken,
            @RequestHeader(name = "Origin", required = false)
            String origin
    ) {
        validateOrigin(origin);

        String accessToken = memberAuthService.refresh(
                inviteCode, refreshToken
        );

        return ApiResponse.ok(new AccessTokenResponse(accessToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @PathVariable String inviteCode,
            @CookieValue(name = "memberRefreshToken", required = false)
            String refreshToken,
            @RequestHeader(name = "Origin", required = false)
            String origin
    ) {
        validateOrigin(origin);

        memberAuthService.logout(inviteCode, refreshToken);

        // 해당 스터디의 RT 쿠키 만료
        ResponseCookie cookie = ResponseCookie
                .from("memberRefreshToken", "")
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite("Lax")
                .path("/api/auth/members/" + inviteCode)
                .maxAge(0)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    // CSRF 공격 방어 목적
    private void validateOrigin(String origin) {
        if (!authProperties.frontendOrigin().equals(origin)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
