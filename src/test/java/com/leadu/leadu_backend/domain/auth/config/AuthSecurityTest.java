package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentMemberId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentUser;
import com.leadu.leadu_backend.domain.auth.controller.AuthController;
import com.leadu.leadu_backend.domain.auth.handler.OAuth2SuccessHandler;
import com.leadu.leadu_backend.domain.auth.service.JwtTokenService;
import com.leadu.leadu_backend.domain.auth.service.RefreshTokenService;
import com.leadu.leadu_backend.domain.auth.type.AuthenticatedUser;
import com.leadu.leadu_backend.domain.leader.controller.LeaderController;
import com.leadu.leadu_backend.domain.leader.dto.LeaderResponse;
import com.leadu.leadu_backend.domain.leader.service.LeaderService;
import com.leadu.leadu_backend.global.exception.GlobalExceptionHandler;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.web.AuthenticatedPrincipalOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        AuthSecurityTest.MvcTestConfig.class
})
public class AuthSecurityTest {

    private static final String ORIGIN = "http://localhost:5173";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private LeaderService leaderService;

    @Autowired
    private JwtTokenService tokenService;

    @Autowired
    private RefreshTokenService refreshService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(decoder, leaderService, tokenService, refreshService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Leader role을 권한으로 변환하고 CurrentLeaderId를 실제 Controller에 주입한다")
    void leaderCanReadProfile() throws Exception {
        mockDecodedToken("leader-token", "LEADER");

        when(leaderService.getMyInfo(7L))
                .thenReturn(
                        new LeaderResponse(
                                7L, "스터디장", "leader@example.com"
                        )
                );

        mvc.perform(get("/api/leaders/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer leader-token"
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7));

        verify(leaderService).getMyInfo(7L);
    }

    @Test
    @DisplayName("동일 ID를 가진 Member라도 Leader 전용 API는 403으로 거부한다")
    void memberCannotAccessLeaderApis() throws Exception {
        mockDecodedToken("member-token", "MEMBER");

        mvc.perform(get("/api/leaders/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer member-token"
                        ))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(head("/api/leaders/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer member-token"
                        ))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/studies")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer member-token"
                        ))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/studies/clarification")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer member-token"
                        ))
                .andExpect(status().isForbidden());

        verifyNoInteractions(leaderService);
    }

    @Test
    @DisplayName("AT가 없거나 유효하지 않으면 보호된 API는 401을 반환한다")
    void unauthenticatedOrInvalidAccessToken() throws Exception {
        mvc.perform(get("/api/leaders/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        when(decoder.decode("invalid-token"))
                .thenThrow(new BadJwtException("invalid"));

        mvc.perform(get("/api/leaders/me")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer invalid-token"
                        ))
                .andExpect(status().isUnauthorized())
                .andExpect(
                        jsonPath("$.code").value("INVALID_ACCESS_TOKEN")
                );

        verifyNoInteractions(leaderService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"LEADER", "MEMBER"})
    @DisplayName("CurrentUser가 역할과 ID를 함께 전달한다")
    void currentUser(String role) throws Exception {
        mockDecodedToken("user-token", role);

        mvc.perform(get("/api/test-auth/current-user")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer user-token"
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role))
                .andExpect(jsonPath("$.userId").value(7));
    }

    @Test
    @DisplayName("CurrentMemberId가 인증된 Member ID를 전달한다")
    void currentMemberId() throws Exception {
        mockDecodedToken("member-token", "MEMBER");

        mvc.perform(get("/api/test-auth/member-id")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer member-token"
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(7));
    }

    @Test
    @DisplayName("유효한 Leader RT로 AT를 재발급할 수 있다")
    void refreshLeaderToken() throws Exception {
        when(refreshService.findLeaderId("leader-rt"))
                .thenReturn(7L);

        when(tokenService.generateLeaderAccessToken(7L))
                .thenReturn("new-at");

        mvc.perform(post("/api/auth/refresh")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .cookie(new Cookie("refreshToken", "leader-rt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new-at"));

        verify(tokenService).generateLeaderAccessToken(7L);
    }

    @Test
    @DisplayName("Leader로 조회되지 않는 RT로는 AT를 재발급할 수 없다")
    void rejectNonLeaderRefreshToken() throws Exception {
        when(refreshService.findLeaderId("not-leader-rt"))
                .thenReturn(null);

        mvc.perform(post("/api/auth/refresh")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .cookie(new Cookie(
                                "refreshToken", "not-leader-rt"
                        )))
                .andExpect(status().isUnauthorized())
                .andExpect(
                        jsonPath("$.code").value("INVALID_REFRESH_TOKEN")
                );

        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Leader 로그아웃은 RT 삭제를 호출하고 쿠키를 만료시킨다")
    void logout() throws Exception {
        mvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .cookie(new Cookie("refreshToken", "leader-rt")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("Max-Age=0")
                ));

        verify(refreshService).deleteLeaderRefreshToken("leader-rt");
    }

    @Test
    @DisplayName("허용하지 않은 Origin의 RT 요청을 거부한다")
    void rejectWrongOrigin() throws Exception {
        mvc.perform(post("/api/auth/refresh")
                        .header(
                                HttpHeaders.ORIGIN,
                                "http://other.example"
                        ))
                .andExpect(status().isForbidden());

        verifyNoInteractions(refreshService, tokenService);
    }

    private void mockDecodedToken(String token, String role) {
        Instant now = Instant.now();

        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", "HS256")
                .subject("7")
                .claim("role", role)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800));

        if ("MEMBER".equals(role)) {
            builder.claim("authVersion", 0);
        }

        when(decoder.decode(token)).thenReturn(builder.build());
    }

    // Member 전용 및 공통 API가 아직 없으므로 테스트용 엔드포인트를 등록한다.
    @RestController
    static class AuthProbeController {

        @GetMapping("/api/test-auth/member-id")
        public Map<String, Long> memberId(
                @CurrentMemberId Long memberId
        ) {
            return Map.of("memberId", memberId);
        }

        @GetMapping("/api/test-auth/current-user")
        public AuthenticatedUser user(
                @CurrentUser AuthenticatedUser user
        ) {
            return user;
        }
    }

    // DB, Redis, Google에 연결하지 않고 실제 SecurityConfig와 MVC를 실행한다.
    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    static class MvcTestConfig {

        @Bean
        AuthProperties authProperties() {
            return new AuthProperties(
                    "not-used-in-mvc-tests",
                    "leadu",
                    Duration.ofMinutes(30),
                    Duration.ofDays(14),
                    false,
                    ORIGIN
            );
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        OAuth2SuccessHandler oAuth2SuccessHandler() {
            return mock(OAuth2SuccessHandler.class);
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return mock(JwtDecoder.class);
        }

        @Bean
        LeaderService leaderService() {
            return mock(LeaderService.class);
        }

        @Bean
        JwtTokenService jwtTokenService() {
            return mock(JwtTokenService.class);
        }

        @Bean
        RefreshTokenService refreshTokenService() {
            return mock(RefreshTokenService.class);
        }

        @Bean
        LeaderController leaderController(LeaderService service) {
            return new LeaderController(service);
        }

        @Bean
        AuthController authController(
                JwtTokenService jwtTokenService,
                RefreshTokenService refreshTokenService,
                AuthProperties authProperties
        ) {
            return new AuthController(
                    jwtTokenService,
                    refreshTokenService,
                    authProperties
            );
        }

        @Bean
        GlobalExceptionHandler globalExceptionHandler() {
            return new GlobalExceptionHandler();
        }

        @Bean
        AuthProbeController authProbeController() {
            return new AuthProbeController();
        }

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            ClientRegistration registration =
                    ClientRegistration.withRegistrationId("google")
                            .clientId("test-client")
                            .clientSecret("test-only")
                            .authorizationGrantType(
                                    AuthorizationGrantType.AUTHORIZATION_CODE
                            )
                            .redirectUri(
                                    "{baseUrl}/api/auth/oauth2/code/{registrationId}"
                            )
                            .authorizationUri(
                                    "https://example.invalid/authorize"
                            )
                            .tokenUri(
                                    "https://example.invalid/token"
                            )
                            .clientName("Test provider")
                            .build();

            return new InMemoryClientRegistrationRepository(
                    registration
            );
        }

        @Bean
        OAuth2AuthorizedClientRepository authorizedClientRepository(
                ClientRegistrationRepository registrations
        ) {
            return new AuthenticatedPrincipalOAuth2AuthorizedClientRepository(
                    new InMemoryOAuth2AuthorizedClientService(registrations)
            );
        }
    }
}