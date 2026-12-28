package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.member.controller.MemberController;
import com.leadu.leadu_backend.domain.member.dto.MemberListItemResponse;
import com.leadu.leadu_backend.domain.member.dto.MemberMeResponse;
import com.leadu.leadu_backend.domain.member.service.MemberQueryService;
import com.leadu.leadu_backend.domain.member.service.MemberService;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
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
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        AuthSecurityTest.MvcTestConfig.class,
        MemberQuerySecurityTest.MemberQueryMvcTestConfig.class
})
class MemberQuerySecurityTest {

    private static final String MY_INFO_URL = "/api/members/me";
    private static final String MEMBERS_URL = "/api/studies/10/members";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private MemberQueryService memberQueryService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(decoder, memberQueryService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Member 토큰으로 본인 정보를 조회할 수 있다")
    void memberCanReadMyInfo() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);

        when(memberQueryService.getMyInfo(7L))
                .thenReturn(new MemberMeResponse(
                        7L, "홍길동", 10L, "Spring 스터디"
                ));

        mvc.perform(get(MY_INFO_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(7))
                .andExpect(jsonPath("$.data.name").value("홍길동"))
                .andExpect(jsonPath("$.data.studyId").value(10))
                .andExpect(jsonPath("$.data.studyName").value("Spring 스터디"))
                .andExpect(jsonPath("$.data.pin").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.pinHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.authVersion").doesNotHaveJsonPath());

        // JWT의 Member ID가 Controller를 통해 Service로 전달되는지 확인
        verify(memberQueryService).getMyInfo(7L);
    }

    @Test
    @DisplayName("Leader 토큰으로 멤버 목록을 조회할 수 있다")
    void leaderCanReadMembers() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        when(memberQueryService.getMembers(7L, 10L))
                .thenReturn(List.of(
                        new MemberListItemResponse(
                                1L, "스터디장", true, Instant.now()
                        ),
                        new MemberListItemResponse(
                                2L, null, false, null
                        )
                ));

        mvc.perform(get(MEMBERS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].memberId").value(1))
                .andExpect(jsonPath("$.data[0].name").value("스터디장"))
                .andExpect(jsonPath("$.data[0].leader").value(true))
                .andExpect(jsonPath("$.data[1].name").value(nullValue()))
                .andExpect(jsonPath("$.data[1].leader").value(false))
                .andExpect(jsonPath("$.data[1].joinedAt").value(nullValue()))
                .andExpect(jsonPath("$.data[1].pin").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data[1].pinHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data[1].authVersion").doesNotHaveJsonPath());

        verify(memberQueryService).getMembers(7L, 10L);
    }

    @Test
    @DisplayName("동일한 사용자 ID라도 다른 역할의 전용 API에 접근할 수 없다")
    void rejectWrongRole() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);
        mockDecodedToken("member-token", AuthRole.MEMBER);

        mvc.perform(get(MY_INFO_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get(MEMBERS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // HEAD 요청으로도 권한 검증을 우회할 수 없어야 함
        mvc.perform(head(MY_INFO_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isForbidden());

        mvc.perform(head(MEMBERS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(memberQueryService);
    }

    @ParameterizedTest
    @ValueSource(strings = {MY_INFO_URL, MEMBERS_URL})
    @DisplayName("AT가 없거나 유효하지 않으면 조회 요청을 거부한다")
    void rejectInvalidAccessToken(String url) throws Exception {
        mvc.perform(get(url))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        when(decoder.decode("invalid-token"))
                .thenThrow(new BadJwtException("invalid"));

        mvc.perform(get(url)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));

        verifyNoInteractions(memberQueryService);
    }

    @Test
    @DisplayName("조회 권한이 없는 스터디는 404를 반환한다")
    void rejectUnownedStudy() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        when(memberQueryService.getMembers(7L, 10L))
                .thenThrow(new BusinessException(ErrorCode.STUDY_NOT_FOUND));

        mvc.perform(get(MEMBERS_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STUDY_NOT_FOUND"));
    }

    // 인증된 사용자 역할과 ID를 포함하는 테스트용 JWT 설정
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

    // 기존 MVC 테스트 설정을 재사용하고 Member 관련 Bean만 추가
    @TestConfiguration(proxyBeanMethods = false)
    static class MemberQueryMvcTestConfig {

        @Bean
        MemberQueryService memberQueryService() {
            return mock(MemberQueryService.class);
        }

        @Bean
        MemberService memberService() {
            return mock(MemberService.class);
        }

        @Bean
        MemberController memberController(
                MemberQueryService queryService,
                MemberService memberService
        ) {
            return new MemberController(queryService, memberService);
        }
    }
}
