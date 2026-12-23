package com.leadu.leadu_backend.domain.auth.type;

import org.springframework.security.oauth2.jwt.Jwt;

public record AuthenticatedUser(
        AuthRole role,
        Long userId
) {
    public static AuthenticatedUser fromJwt(Jwt jwt) {
        return new AuthenticatedUser(
                AuthRole.valueOf(jwt.getClaimAsString("role")),
                Long.valueOf(jwt.getSubject())
        );
    }
}
