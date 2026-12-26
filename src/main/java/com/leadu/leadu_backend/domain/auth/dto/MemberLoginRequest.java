package com.leadu.leadu_backend.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MemberLoginRequest(

        @NotBlank
        String name,

        @NotBlank
        @Pattern(regexp = "[0-9]{4}")
        String pin
) {
}
