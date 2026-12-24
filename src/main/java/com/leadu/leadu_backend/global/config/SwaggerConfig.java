package com.leadu.leadu_backend.global.config;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentMemberId;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentUser;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    private static final String BEARER_AUTH = "bearerAuth";

    // 로그인 정보는 토큰에서 꺼내므로 요청 파라미터에서 숨김
    static {
        SpringDocUtils.getConfig().addAnnotationsToIgnore(
                CurrentLeaderId.class,
                CurrentMemberId.class,
                CurrentUser.class
        );
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LeadU API")
                        .version("v1"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
