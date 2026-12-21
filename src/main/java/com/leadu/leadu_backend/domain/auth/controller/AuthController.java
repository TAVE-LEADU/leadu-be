package com.leadu.leadu_backend.domain.auth.controller;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.dto.AccessTokenResponse;
import com.leadu.leadu_backend.domain.auth.service.JwtTokenService;
import com.leadu.leadu_backend.domain.auth.service.RefreshTokenService;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import com.leadu.leadu_backend.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties authProperties;

    @PostMapping("/refresh")
    public ApiResponse<AccessTokenResponse> refresh(
            @CookieValue(name = "refreshToken", required = false)
            String refreshToken,
            @RequestHeader(name = "Origin", required = false)
            String origin
    ) {
        validateOrigin(origin);

        if (refreshToken == null) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Long leaderId = refreshTokenService.findLeaderId(refreshToken);

        if (leaderId == null) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        String accessToken = jwtTokenService.generateLeaderAccessToken(leaderId);

        return ApiResponse.ok(new AccessTokenResponse(accessToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refreshToken", required = false)
            String refreshToken,
            @RequestHeader(name = "Origin", required = false)
            String origin
    ) {
        validateOrigin(origin);

        if (refreshToken != null) {
            refreshTokenService.deleteLeaderRefreshToken(refreshToken);
        }

        ResponseCookie cookie = ResponseCookie
                .from("refreshToken", "")
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite("Lax")
                .path("/api/auth")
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
