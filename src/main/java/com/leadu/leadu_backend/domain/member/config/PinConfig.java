package com.leadu.leadu_backend.domain.member.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

@Configuration
public class PinConfig {

    @Bean
    public PasswordEncoder pinPasswordEncoder(
            @Value("${member.pin-secret}") String pinSecret
    ) {
        if (pinSecret.isBlank()) {
            throw new IllegalStateException("PIN_SECRET 설정이 필요합니다.");
        }

        return new Pbkdf2PasswordEncoder(
                pinSecret,
                16,
                600_000,
                Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256
        );
    }
}