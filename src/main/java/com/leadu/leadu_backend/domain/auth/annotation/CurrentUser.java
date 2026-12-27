package com.leadu.leadu_backend.domain.auth.annotation;

import org.springframework.security.core.annotation.CurrentSecurityContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@CurrentSecurityContext(
        expression = "T(com.leadu.leadu_backend.domain.auth.type.AuthenticatedUser)"
                + ".fromJwt(authentication.token)"
)
public @interface CurrentUser {
}