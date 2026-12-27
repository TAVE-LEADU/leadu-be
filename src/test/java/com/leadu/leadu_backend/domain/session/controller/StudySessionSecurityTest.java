package com.leadu.leadu_backend.domain.session.controller;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.config.SecurityConfig;
import com.leadu.leadu_backend.domain.auth.handler.OAuth2SuccessHandler;
import com.leadu.leadu_backend.domain.session.service.StudySessionService;
import com.leadu.leadu_backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.AuthenticatedPrincipalOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        StudySessionSecurityTest.MvcTestConfig.class
})
class StudySessionSecurityTest {

    private static final String SESSIONS_URL = "/api/studies/10/sessions";
    private static final String CANCEL_URL = "/api/studies/10/sessions/3/cancel";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private StudySessionService studySessionService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(decoder, studySessionService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("스터디장 토큰이면 휴강 미리보기를 호출할 수 있다")
    void leaderCanPreviewCancel() throws Exception {
        mockDecodedToken("leader-token", "LEADER");

        mvc.perform(post(CANCEL_URL)
                        .param("preview", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isOk());

        verify(studySessionService).cancel(7L, 10L, 3L, true);
    }

    @Test
    @DisplayName("같은 ID의 스터디원 토큰이어도 휴강은 403으로 거부한다")
    void memberCannotCancel() throws Exception {
        mockDecodedToken("member-token", "MEMBER");

        mvc.perform(post(CANCEL_URL)
                        .param("preview", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(studySessionService);
    }

    @Test
    @DisplayName("스터디원 토큰으로는 회차 목록도 403으로 거부한다")
    void memberCannotGetSessions() throws Exception {
        mockDecodedToken("member-token", "MEMBER");

        mvc.perform(get(SESSIONS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(studySessionService);
    }

    @Test
    @DisplayName("스터디장 토큰이면 회차 목록을 조회할 수 있다")
    void leaderCanGetSessions() throws Exception {
        mockDecodedToken("leader-token", "LEADER");
        when(studySessionService.getSessions(7L, 10L)).thenReturn(List.of());

        mvc.perform(get(SESSIONS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isOk());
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
                    "http://localhost:5173"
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
        StudySessionService studySessionService() {
            return mock(StudySessionService.class);
        }

        @Bean
        StudySessionController studySessionController(StudySessionService service) {
            return new StudySessionController(service);
        }

        @Bean
        GlobalExceptionHandler globalExceptionHandler() {
            return new GlobalExceptionHandler();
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
                            .authorizationUri("https://example.invalid/authorize")
                            .tokenUri("https://example.invalid/token")
                            .clientName("Test provider")
                            .build();

            return new InMemoryClientRegistrationRepository(registration);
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
