package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.submission.controller.SubmissionController;
import com.leadu.leadu_backend.domain.submission.dto.MySubmissionResponse;
import com.leadu.leadu_backend.domain.submission.dto.SubmissionStatus;
import com.leadu.leadu_backend.domain.submission.service.SubmissionService;
import com.leadu.leadu_backend.domain.submission.service.ThisWeekService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        AuthSecurityTest.MvcTestConfig.class,
        SubmissionSecurityTest.SubmissionMvcTestConfig.class
})
class SubmissionSecurityTest {

    private static final String SUBMIT_URL = "/api/members/me/weeks/3/submission";
    private static final String LIST_URL = "/api/studies/10/weeks/3/submissions";
    private static final String THIS_WEEK_URL = "/api/members/me/this-week";
    private static final String COMMENT_URL = "/api/studies/10/submissions/5/comment";
    private static final String SUBMIT_BODY = """
            {"mainLink": "https://figma.com/board", "checkedCriteria": [1, 3]}
            """;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private ThisWeekService thisWeekService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(decoder, submissionService, thisWeekService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("스터디원 토큰이면 과제를 제출할 수 있다")
    void memberCanSubmit() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);
        when(submissionService.submit(eq(7L), eq(3), any())).thenReturn(new MySubmissionResponse(
                1L, 3, SubmissionStatus.SUBMITTED, LocalDateTime.now(),
                "https://figma.com/board", null, List.of(1, 3), null, null, null, null
        ));

        mvc.perform(put(SUBMIT_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SUBMIT_BODY))
                .andExpect(status().isOk());

        verify(submissionService).submit(eq(7L), eq(3), any());
    }

    @Test
    @DisplayName("스터디장 토큰으로는 스터디원 제출 API를 호출할 수 없다")
    void leaderCannotSubmit() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        mvc.perform(put(SUBMIT_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SUBMIT_BODY))
                .andExpect(status().isForbidden());

        verifyNoInteractions(submissionService);
    }

    @Test
    @DisplayName("링크 없이 제출하면 400으로 거부한다")
    void rejectBlankMainLink() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);

        mvc.perform(put(SUBMIT_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mainLink\": \" \", \"checkedCriteria\": [0]}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(submissionService);
    }

    @Test
    @DisplayName("스터디장 토큰이면 주차별 제출 현황을 볼 수 있다")
    void leaderCanReadSubmissions() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);
        when(submissionService.getWeekSubmissions(7L, 10L, 3)).thenReturn(List.of());

        mvc.perform(get(LIST_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("스터디원 토큰으로는 제출 현황과 코멘트 API를 호출할 수 없다")
    void memberCannotUseLeaderApis() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);

        mvc.perform(get(LIST_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden());
        mvc.perform(put(COMMENT_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\": \"좋아요\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(submissionService);
    }

    @Test
    @DisplayName("스터디원 토큰이면 이번 주 과제 정보를 볼 수 있다")
    void memberCanReadThisWeek() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);

        mvc.perform(get(THIS_WEEK_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isOk());

        verify(thisWeekService).getThisWeek(7L);
    }

    @Test
    @DisplayName("스터디장 토큰으로는 이번 주 과제 정보를 볼 수 없다")
    void leaderCannotReadThisWeek() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        mvc.perform(get(THIS_WEEK_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(thisWeekService);
    }

    private void mockDecodedToken(String token, AuthRole role) {
        Instant now = Instant.now();

        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", "HS256")
                .subject("7")
                .claim("role", role.name())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800));

        if (role == AuthRole.MEMBER) {
            builder.claim("authVersion", 0);
        }

        when(decoder.decode(token)).thenReturn(builder.build());
    }

    // 기존 MVC 테스트 설정을 재사용하고 제출 관련 Bean만 추가
    @TestConfiguration(proxyBeanMethods = false)
    static class SubmissionMvcTestConfig {

        @Bean
        SubmissionService submissionService() {
            return mock(SubmissionService.class);
        }

        @Bean
        ThisWeekService thisWeekService() {
            return mock(ThisWeekService.class);
        }

        @Bean
        SubmissionController submissionController(SubmissionService service, ThisWeekService thisWeekService) {
            return new SubmissionController(service, thisWeekService);
        }
    }
}
