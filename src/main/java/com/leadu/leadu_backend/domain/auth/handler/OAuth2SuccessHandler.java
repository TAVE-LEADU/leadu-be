package com.leadu.leadu_backend.domain.auth.handler;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.service.RefreshTokenService;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.leader.service.LeaderService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final LeaderService leaderService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties authProperties;
    private final OAuth2AuthorizedClientRepository authorizedClientRepository;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {

        String redirectUrl =
                authProperties.frontendOrigin() + "/auth/callback";

        try {
            OidcUser oidcUser = (OidcUser) authentication.getPrincipal();

            String googleId = oidcUser.getSubject();
            String name = oidcUser.getFullName();
            String email = oidcUser.getEmail();

            if (googleId == null || googleId.isBlank()
                    || name == null || name.isBlank()
                    || email == null || email.isBlank()) {

                redirectUrl += "?error=google_login_failed";

            } else {
                Leader leader = leaderService.findOrCreate(
                        googleId, name, email
                );

                Cookie oldCookie = WebUtils.getCookie(request, "refreshToken");

                if (oldCookie != null) {
                    refreshTokenService.deleteLeaderRefreshToken(oldCookie.getValue());
                }

                String refreshToken =
                        refreshTokenService.generateLeaderRefreshToken(leader.getId());

                ResponseCookie cookie = ResponseCookie
                        .from("refreshToken", refreshToken)
                        .httpOnly(true)
                        .secure(authProperties.cookieSecure())
                        .sameSite("Lax")
                        .path("/api/auth")
                        .maxAge(authProperties.refreshTokenExpiration())
                        .build();

                response.addHeader(
                        HttpHeaders.SET_COOKIE, cookie.toString()
                );
            }

        } catch (RuntimeException e) {
            log.error("로그인 후처리 중 서버 오류 발생", e);
            redirectUrl = authProperties.frontendOrigin()
                    + "/auth/callback?error=google_login_failed";

        } finally {
            // Google 토큰 및 임시 세션 정리
            authorizedClientRepository.removeAuthorizedClient(
                    "google", authentication, request, response
            );

            new SecurityContextLogoutHandler()
                    .logout(request, response, authentication);
        }

        response.sendRedirect(redirectUrl);
    }
}