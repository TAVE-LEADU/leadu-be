package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.member.dto.MemberPinResponse;
import com.leadu.leadu_backend.domain.member.service.MemberService;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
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

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = {
        SecurityConfig.class,
        AuthSecurityTest.MvcTestConfig.class,
        MemberQuerySecurityTest.MemberQueryMvcTestConfig.class
})
class MemberSecurityTest {

    private static final String PIN_URL = "/api/studies/10/members/7/pin";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private MemberService memberService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(decoder, memberService);

        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Leader 토큰으로 PIN을 재발급하고 원본 PIN 응답의 캐싱을 방지한다")
    void leaderCanReissuePin() throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        when(memberService.reissuePin(1L, 10L, 7L))
                .thenReturn(new MemberPinResponse(7L, "0382"));

        mvc.perform(post(PIN_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(7))
                .andExpect(jsonPath("$.data.pin").value("0382"))
                .andExpect(jsonPath("$.data.pinHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.authVersion").doesNotHaveJsonPath())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        containsString("no-store")
                ));

        verify(memberService).reissuePin(1L, 10L, 7L);
    }

    @Test
    @DisplayName("Member 토큰으로 PIN 재발급 API에 접근할 수 없다")
    void rejectMemberRole() throws Exception {
        mockDecodedToken("member-token", AuthRole.MEMBER);

        mvc.perform(post(PIN_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer member-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verifyNoInteractions(memberService);
    }

    @Test
    @DisplayName("AT가 없거나 유효하지 않으면 PIN 재발급 요청을 거부한다")
    void rejectInvalidAccessToken() throws Exception {
        mvc.perform(post(PIN_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        when(decoder.decode("invalid-token"))
                .thenThrow(new BadJwtException("invalid"));

        mvc.perform(post(PIN_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"));

        verifyNoInteractions(memberService);
    }

    @ParameterizedTest
    @CsvSource({
            "STUDY_NOT_FOUND, 404",
            "MEMBER_NOT_FOUND, 404",
            "INVALID_REQUEST, 400"
    })
    @DisplayName("PIN 재발급 실패 시 지정된 상태 코드와 에러 코드를 반환한다")
    void rejectBusinessError(
            ErrorCode errorCode,
            int expectedStatus
    ) throws Exception {
        mockDecodedToken("leader-token", AuthRole.LEADER);

        when(memberService.reissuePin(1L, 10L, 7L))
                .thenThrow(new BusinessException(errorCode));

        mvc.perform(post(PIN_URL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer leader-token"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.code").value(errorCode.name()));
    }

    // 인증된 사용자 역할과 ID를 포함하는 테스트용 JWT 설정
    private void mockDecodedToken(String token, AuthRole role) {
        Instant now = Instant.now();

        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", "HS256")
                .subject("1")
                .claim("role", role.name())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800));

        if (role == AuthRole.MEMBER) {
            builder.claim("authVersion", 0);
        }

        when(decoder.decode(token)).thenReturn(builder.build());
    }
}
