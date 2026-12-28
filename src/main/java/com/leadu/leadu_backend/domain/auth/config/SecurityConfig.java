package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.handler.OAuth2SuccessHandler;
import com.leadu.leadu_backend.domain.auth.type.AuthRole;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import com.leadu.leadu_backend.global.response.ErrorResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final OAuth2SuccessHandler oAuth2SuccessHandler;
    private final AuthProperties authProperties;
    private final JsonMapper jsonMapper;

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return converter;
    }

    @Bean
    @Order(1)
    public SecurityFilterChain oauth2FilterChain(HttpSecurity http)
            throws Exception {

        http
                .securityMatcher("/api/auth/oauth2/**")
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll()
                )
                .logout(logout -> logout.disable())
                .oauth2Login(oauth2 -> oauth2
                        .authorizationEndpoint(endpoint -> endpoint
                                .baseUri("/api/auth/oauth2/authorization")
                        )
                        .redirectionEndpoint(endpoint -> endpoint
                                .baseUri("/api/auth/oauth2/code/*")
                        )
                        .successHandler(oAuth2SuccessHandler)
                        .failureHandler((request, response, exception) ->
                                response.sendRedirect(
                                        authProperties.frontendOrigin() + "/auth/callback?error=google_login_failed"
                                )
                        )
                );

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter
    ) throws Exception {

        http
                .cors(cors -> cors
                        .configurationSource(corsConfigurationSource())
                )
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/api/**")
                )
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/refresh",
                                "/api/auth/logout"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET, "/api/invitations/*"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/members/*/login",
                                "/api/auth/members/*/refresh",
                                "/api/auth/members/*/logout"
                        ).permitAll()
                        .requestMatchers("/api/leaders/me")
                        .hasRole(AuthRole.LEADER.name())
                        .requestMatchers("/api/members/me")
                        .hasRole(AuthRole.MEMBER.name())
                        .requestMatchers("/api/studies/*/members")
                        .hasRole(AuthRole.LEADER.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/studies/*/members/*/pin"
                        ).hasRole(AuthRole.LEADER.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/studies",
                                "/api/studies/clarification"
                        ).hasRole(AuthRole.LEADER.name())
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/studies/*/weeks/*/publish"
                        ).hasRole(AuthRole.LEADER.name())
                        .requestMatchers("/api/studies/*/sessions/**")
                        .hasRole(AuthRole.LEADER.name())
                        .requestMatchers("/api/members/me/weeks/**")
                        .hasRole(AuthRole.MEMBER.name())
                        .requestMatchers(
                                "/api/studies/*/weeks/*/submissions",
                                "/api/studies/*/submissions/**"
                        ).hasRole(AuthRole.LEADER.name())
                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(resource -> resource
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(this::handleAuthenticationFailure)
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(this::handleAuthenticationFailure)
                        .accessDeniedHandler((request, response, e) ->
                                writeErrorResponse(response, ErrorCode.FORBIDDEN)
                        )
                );

        return http.build();
    }

    private void handleAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {

        new BearerTokenAuthenticationEntryPoint()
                .commence(request, response, exception);

        ErrorCode errorCode;

        if (response.getStatus() == 400) {
            errorCode = ErrorCode.INVALID_REQUEST;
        } else if (exception instanceof OAuth2AuthenticationException) {
            errorCode = ErrorCode.INVALID_ACCESS_TOKEN;
        } else {
            errorCode = ErrorCode.UNAUTHORIZED;
        }

        writeErrorResponse(response, errorCode);
    }

    private void writeErrorResponse(
            HttpServletResponse response,
            ErrorCode errorCode
    ) throws IOException {

        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(
                jsonMapper.writeValueAsString(
                        new ErrorResponse(
                                errorCode.name(),
                                errorCode.getMessage()
                        )
                )
        );
    }

    private UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(
                List.of(authProperties.frontendOrigin())
        );
        config.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE")
        );
        config.setAllowedHeaders(
                List.of("Content-Type", "Authorization")
        );
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", config);

        return source;
    }
}