package com.leadu.leadu_backend.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RefreshTokenData(
        AuthRole role,
        Long userId,
        Integer authVersion
) {
}