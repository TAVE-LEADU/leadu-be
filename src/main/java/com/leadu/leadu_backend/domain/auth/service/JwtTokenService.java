package com.leadu.leadu_backend.domain.auth.service;

import com.leadu.leadu_backend.domain.auth.config.AuthProperties;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final AuthProperties authProperties;

    public String generateLeaderAccessToken(Long leaderId) {
        return generateAccessToken(leaderId, AuthRole.LEADER, null);
    }

    public String generateMemberAccessToken(Long memberId, int authVersion) {
        return generateAccessToken(memberId, AuthRole.MEMBER, authVersion);
    }

    private String generateAccessToken(
            Long userId, AuthRole role, Integer authVersion
    ) {
        Instant now = Instant.now();

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(authProperties.issuer())
                .subject(userId.toString())
                .claim("role", role.name())
                .issuedAt(now)
                .expiresAt(now.plus(authProperties.accessTokenExpiration()));

        if (role == AuthRole.MEMBER) {
            claims.claim("authVersion", authVersion);
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims.build())
        ).getTokenValue();
    }
}