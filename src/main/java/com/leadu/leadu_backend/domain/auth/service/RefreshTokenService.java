package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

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

    public String generateRefreshToken(Long leaderId) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        redisTemplate.opsForValue().set(
                getKey(token),
                leaderId.toString(),
                authProperties.refreshTokenExpiration()
        );

        return token;
    }

    // Access Token 재발급 시 사용
    public Long findLeaderId(String token) {
        String value = redisTemplate.opsForValue().get(getKey(token));

        return value == null ? null : Long.valueOf(value);
    }

    // 로그아웃, 동일 브라우저 재로그인 시 사용
    public void deleteRefreshToken(String token) {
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