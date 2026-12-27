package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.dto.RefreshTokenData;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthProperties authProperties;
    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;

    public String generateLeaderRefreshToken(Long leaderId) {
        return generateRefreshToken(
                new RefreshTokenData(AuthRole.LEADER, leaderId, null)
        );
    }

    public String generateMemberRefreshToken(Long memberId, int authVersion) {
        return generateRefreshToken(
                new RefreshTokenData(AuthRole.MEMBER, memberId, authVersion)
        );
    }

    private String generateRefreshToken(RefreshTokenData data) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        redisTemplate.opsForValue().set(
                getKey(token),
                jsonMapper.writeValueAsString(data),
                authProperties.refreshTokenExpiration()
        );

        return token;
    }

    public RefreshTokenData findRefreshTokenData(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        String value = redisTemplate.opsForValue().get(getKey(token));

        if (value == null) {
            return null;
        }

        try {
            RefreshTokenData data = jsonMapper.readValue(value, RefreshTokenData.class);

            if (data == null
                    || data.role() == null
                    || data.userId() == null
                    || data.userId() <= 0) {
                return null;
            }

            if (data.role() == AuthRole.LEADER
                    && data.authVersion() != null) {
                return null;
            }

            if (data.role() == AuthRole.MEMBER
                    && (data.authVersion() == null
                    || data.authVersion() < 0)) {
                return null;
            }

            return data;

        } catch (JacksonException e) {
            return null;
        }
    }

    // Access Token 재발급 시 사용
    public Long findLeaderId(String token) {
        RefreshTokenData data = findRefreshTokenData(token);

        if (data == null || data.role() != AuthRole.LEADER) {
            return null;
        }

        return data.userId();
    }

    // Leader 로그아웃, 동일 브라우저 재로그인 시 사용
    public void deleteLeaderRefreshToken(String token) {
        if (findLeaderId(token) != null) {
            deleteRefreshToken(token);
        }
    }

    // 인증 유형 및 접근 범위가 검증된 RT 삭제
    void deleteRefreshToken(String token) {
        redisTemplate.delete(getKey(token));
    }

    private String getKey(String token) {
        return "refresh:" + hash(token);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}