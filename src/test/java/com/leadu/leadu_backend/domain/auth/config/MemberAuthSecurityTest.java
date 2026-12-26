package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.controller.MemberAuthController;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginRequest;
import com.leadu.leadu_backend.domain.auth.dto.MemberLoginTokens;
import com.leadu.leadu_backend.domain.auth.service.MemberAuthService;
import com.leadu.leadu_backend.domain.member.controller.MemberInvitationController;
import com.leadu.leadu_backend.domain.member.dto.MemberInvitationResponse;
import com.leadu.leadu_backend.domain.member.service.MemberInvitationService;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        AuthSecurityTest.MvcTestConfig.class,
        MemberAuthSecurityTest.MemberMvcTestConfig.class
})
class MemberAuthSecurityTest {

    private static final String ORIGIN = "http://localhost:5173";
    private static final String INVITE_CODE = "invite-code";

    private static final String BASE_URL =
            "/api/auth/members/" + INVITE_CODE;

    private static final String LOGIN_BODY = """
            {
                "name": "홍길동",
                "pin": "0123"
            }
            """;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MemberAuthService memberAuthService;

    @Autowired
    private MemberInvitationService memberInvitationService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(memberAuthService, memberInvitationService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("인증 없이 초대 스터디 정보를 조회할 수 있다")
    void getInvitationInfo() throws Exception {
        when(memberInvitationService.getInvitationInfo(INVITE_CODE))
                .thenReturn(new MemberInvitationResponse(
                        10L, "Spring 스터디", "스터디장"
                ));

        mvc.perform(get("/api/invitations/{inviteCode}", INVITE_CODE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studyId").value(10))
                .andExpect(jsonPath("$.data.studyName").value("Spring 스터디"))
                .andExpect(jsonPath("$.data.leaderName").value("스터디장"));
    }

    @Test
    @DisplayName("존재하지 않는 초대 코드는 404를 반환한다")
    void rejectInvalidInviteCode() throws Exception {
        when(memberInvitationService.getInvitationInfo(INVITE_CODE))
                .thenThrow(new BusinessException(ErrorCode.STUDY_NOT_FOUND));

        mvc.perform(get("/api/invitations/{inviteCode}", INVITE_CODE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STUDY_NOT_FOUND"));
    }

    @Test
    @DisplayName("인증 없이 PIN 로그인하고 AT와 스터디별 RT 쿠키를 발급받는다")
    void login() throws Exception {
        MemberLoginRequest request = new MemberLoginRequest("홍길동", "0123");

        when(memberAuthService.login(INVITE_CODE, request, "old-rt"))
                .thenReturn(new MemberLoginTokens("new-at", "new-rt"));

        mvc.perform(post(BASE_URL + "/login")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY)
                        .cookie(
                                new Cookie("memberRefreshToken", "old-rt"),
                                new Cookie("refreshToken", "leader-rt")
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new-at"))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        allOf(
                                containsString("memberRefreshToken=new-rt"),
                                containsString("Path=" + BASE_URL),
                                containsString("HttpOnly"),
                                containsString("SameSite=Lax"),
                                containsString("Max-Age=1209600")
                        )
                ));

        // Leader 쿠키가 아닌 해당 Member 쿠키를 Service에 전달하는지 확인
        verify(memberAuthService).login(INVITE_CODE, request, "old-rt");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"홍길동\",\"pin\":\"123\"}",
            "{\"name\":\"홍길동\",\"pin\":\"abcd\"}",
            "{\"name\":\" \",\"pin\":\"0123\"}",
            "{\"name\":\"홍길동\"}"
    })
    @DisplayName("잘못된 로그인 요청은 400을 반환한다")
    void rejectInvalidLoginRequest(String body) throws Exception {
        mvc.perform(post(BASE_URL + "/login")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(memberAuthService);
    }

    @Test
    @DisplayName("PIN 인증 실패 시 401을 반환하고 RT 쿠키를 발급하지 않는다")
    void rejectFailedLogin() throws Exception {
        when(memberAuthService.login(
                INVITE_CODE,
                new MemberLoginRequest("홍길동", "0123"),
                null
        )).thenThrow(new BusinessException(
                ErrorCode.INVALID_MEMBER_CREDENTIALS
        ));

        mvc.perform(post(BASE_URL + "/login")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(
                        "INVALID_MEMBER_CREDENTIALS"
                ))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    @DisplayName("AT 없이 Member RT 쿠키로 AT를 재발급할 수 있다")
    void refresh() throws Exception {
        when(memberAuthService.refresh(INVITE_CODE, "member-rt"))
                .thenReturn("new-at");

        mvc.perform(post(BASE_URL + "/refresh")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .cookie(new Cookie("memberRefreshToken", "member-rt")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new-at"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        verify(memberAuthService).refresh(INVITE_CODE, "member-rt");
    }

    @Test
    @DisplayName("Member RT 쿠키 없이 AT를 재발급할 수 없다")
    void rejectMissingRefreshToken() throws Exception {
        when(memberAuthService.refresh(INVITE_CODE, null))
                .thenThrow(new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        mvc.perform(post(BASE_URL + "/refresh")
                        .header(HttpHeaders.ORIGIN, ORIGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"member-rt"})
    @DisplayName("로그아웃은 RT 쿠키 존재 여부와 관계없이 해당 스터디의 쿠키를 만료시킨다")
    void logout(String token) throws Exception {
        MockHttpServletRequestBuilder request =
                post(BASE_URL + "/logout")
                        .header(HttpHeaders.ORIGIN, ORIGIN);

        if (token != null) {
            request.cookie(new Cookie("memberRefreshToken", token));
        }

        mvc.perform(request)
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        allOf(
                                containsString("memberRefreshToken="),
                                containsString("Path=" + BASE_URL),
                                containsString("Max-Age=0")
                        )
                ));

        verify(memberAuthService).logout(INVITE_CODE, token);
    }

    @ParameterizedTest
    @ValueSource(strings = {"login", "refresh", "logout"})
    @DisplayName("Origin이 누락되거나 허용되지 않으면 인증 요청을 거부한다")
    void rejectInvalidOrigin(String endpoint) throws Exception {
        // Origin이 없는 경우 Controller의 검증 로직이 동작하는지 확인
        mvc.perform(post(BASE_URL + "/" + endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // 허용되지 않은 Origin도 거부
        mvc.perform(post(BASE_URL + "/" + endpoint)
                        .header(HttpHeaders.ORIGIN, "http://other.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isForbidden());

        verifyNoInteractions(memberAuthService);
    }

    // 기존 MVC 테스트 설정에 Member 관련 Bean만 추가한다.
    @TestConfiguration(proxyBeanMethods = false)
    static class MemberMvcTestConfig {

        @Bean
        MemberAuthService memberAuthService() {
            return mock(MemberAuthService.class);
        }

        @Bean
        MemberInvitationService memberInvitationService() {
            return mock(MemberInvitationService.class);
        }

        @Bean
        MemberAuthController memberAuthController(
                MemberAuthService service,
                AuthProperties properties
        ) {
            return new MemberAuthController(service, properties);
        }

        @Bean
        MemberInvitationController memberInvitationController(
                MemberInvitationService service
        ) {
            return new MemberInvitationController(service);
        }
    }
}
