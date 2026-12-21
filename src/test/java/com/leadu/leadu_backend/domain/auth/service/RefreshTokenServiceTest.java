package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.dto.RefreshTokenData;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class RefreshTokenServiceTest {

    private static final Duration TTL = Duration.ofDays(14);
    private static final String TOKEN = "test-token";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> values;
    private JsonMapper mapper;
    private RefreshTokenService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);

        when(redisTemplate.opsForValue()).thenReturn(values);

        mapper = JsonMapper.builder().build();

        AuthProperties properties = new AuthProperties(
                "not-used-in-rt-tests",
                "leadu",
                Duration.ofMinutes(30),
                TTL,
                false,
                "http://localhost:5173"
        );

        service = new RefreshTokenService(
                properties, redisTemplate, mapper
        );
    }

    @Test
    @DisplayName("Leader RT를 해싱한 키와 role이 포함된 JSON 및 기존 TTL로 저장한다")
    void generateLeaderToken() throws Exception {
        String token = service.generateLeaderRefreshToken(7L);

        assertEquals(32, Base64.getUrlDecoder().decode(token).length);

        var expected = mapper.readTree(
                "{\"role\":\"LEADER\",\"userId\":7}"
        );

        verify(values).set(
                eq(key(token)),
                argThat(json -> mapper.readTree(json).equals(expected)),
                eq(TTL)
        );
    }

    @Test
    @DisplayName("Member RT 저장값에 인증 버전을 포함한다")
    void generateMemberToken() throws Exception {
        String token = service.generateMemberRefreshToken(7L, 3);

        var expected = mapper.readTree(
                "{\"role\":\"MEMBER\",\"userId\":7,\"authVersion\":3}"
        );

        verify(values).set(
                eq(key(token)),
                argThat(json -> mapper.readTree(json).equals(expected)),
                eq(TTL)
        );
    }

    @Test
    @DisplayName("동일 사용자에게 서로 다른 RT를 발급하고 동일한 TTL을 적용한다")
    void generateDistinctTokens() {
        String first = service.generateLeaderRefreshToken(7L);
        String second = service.generateLeaderRefreshToken(7L);

        assertNotEquals(first, second);

        verify(values, times(2))
                .set(anyString(), anyString(), eq(TTL));
    }

    @Test
    @DisplayName("Leader RT에서만 Leader ID를 반환한다")
    void findLeaderId() throws Exception {
        when(values.get(key(TOKEN)))
                .thenReturn(
                        "{\"role\":\"LEADER\",\"userId\":7}",
                        "{\"role\":\"MEMBER\",\"userId\":7,\"authVersion\":0}"
                );

        assertEquals(7L, service.findLeaderId(TOKEN));
        assertNull(service.findLeaderId(TOKEN));
    }

    @Test
    @DisplayName("Member RT의 role, ID 및 인증 버전을 복원한다")
    void findMemberData() throws Exception {
        when(values.get(key(TOKEN)))
                .thenReturn(
                        "{\"role\":\"MEMBER\",\"userId\":7,\"authVersion\":0}"
                );

        assertEquals(
                new RefreshTokenData(AuthRole.MEMBER, 7L, 0),
                service.findRefreshTokenData(TOKEN)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "7",
            "not-json",
            "null",
            "{}",
            "{\"userId\":7}",
            "{\"role\":\"ADMIN\",\"userId\":7}",
            "{\"role\":\"LEADER\"}",
            "{\"role\":\"LEADER\",\"userId\":0}",
            "{\"role\":\"LEADER\",\"userId\":7,\"authVersion\":0}",
            "{\"role\":\"MEMBER\",\"userId\":7}",
            "{\"role\":\"MEMBER\",\"userId\":7,\"authVersion\":-1}"
    })
    @DisplayName("기존 저장 형식 및 잘못된 RT 데이터를 거부한다")
    void rejectInvalidData(String value) throws Exception {
        when(values.get(key(TOKEN))).thenReturn(value);

        assertNull(service.findRefreshTokenData(TOKEN));
    }

    @Test
    @DisplayName("만료되거나 누락된 RT 및 빈 입력을 거부한다")
    void rejectMissingToken() throws Exception {
        when(values.get(key(TOKEN))).thenReturn(null);

        assertNull(service.findRefreshTokenData(TOKEN));
        assertNull(service.findRefreshTokenData(null));
        assertNull(service.findRefreshTokenData(" "));

        verify(values).get(key(TOKEN));
    }

    @Test
    @DisplayName("Leader 로그아웃에서는 Leader RT만 삭제한다")
    void deleteOnlyLeaderToken() throws Exception {
        when(values.get(key(TOKEN)))
                .thenReturn(
                        "{\"role\":\"MEMBER\",\"userId\":7,\"authVersion\":0}",
                        "{\"role\":\"LEADER\",\"userId\":7}"
                );

        service.deleteLeaderRefreshToken(TOKEN);

        verify(redisTemplate, never()).delete(anyString());

        service.deleteLeaderRefreshToken(TOKEN);

        verify(redisTemplate).delete(key(TOKEN));
    }

    private String key(String token) throws Exception {
        byte[] hashed = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));

        return "refresh:" + HexFormat.of().formatHex(hashed);
    }
}
