package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtIdentityValidator implements OAuth2TokenValidator<Jwt> {

    private final MemberRepository memberRepository;

    @Override
    @NullMarked
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Long userId;

        try {
            userId = Long.parseLong(jwt.getSubject());

            if (userId <= 0) {
                return invalid();
            }
        } catch (NumberFormatException e) {
            return invalid();
        }

        Object role = jwt.getClaims().get("role");

        if (AuthRole.LEADER.name().equals(role)) {
            return jwt.getClaims().containsKey("authVersion")
                    ? invalid()
                    : OAuth2TokenValidatorResult.success();
        }

        if (!AuthRole.MEMBER.name().equals(role)) {
            return invalid();
        }

        Object version = jwt.getClaims().get("authVersion");

        if (!(version instanceof Integer) && !(version instanceof Long)) {
            return invalid();
        }

        long authVersion = ((Number) version).longValue();

        if (authVersion < 0) {
            return invalid();
        }

        boolean valid = memberRepository.findById(userId)
                .filter(member -> member.getLeader() == null)
                .filter(member -> member.getJoinedAt() != null)
                .filter(member -> member.getRemovedAt() == null)
                .filter(member -> member.getAuthVersion() == authVersion)
                .isPresent();

        return valid
                ? OAuth2TokenValidatorResult.success()
                : invalid();
    }

    private OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                        "invalid_token",
                        "유효하지 않은 액세스 토큰입니다.",
                        null
                )
        );
    }
}
