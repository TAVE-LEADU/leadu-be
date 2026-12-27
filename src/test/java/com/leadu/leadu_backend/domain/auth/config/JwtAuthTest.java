package com.leadu.leadu_backend.domain.auth.config;

import com.leadu.leadu_backend.domain.auth.service.JwtTokenService;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class JwtAuthTest {

    private static final long USER_ID = 7L;

    private AuthProperties properties;
    private MemberRepository memberRepository;
    private JwtEncoder encoder;
    private JwtDecoder decoder;
    private JwtTokenService tokenService;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);

        properties = new AuthProperties(
                Base64.getEncoder().encodeToString(key),
                "leadu",
                Duration.ofMinutes(30),
                Duration.ofDays(14),
                false,
                "http://localhost:5173"
        );

        memberRepository = mock(MemberRepository.class);

        JwtConfig config = new JwtConfig();
        var secretKey = config.jwtSecretKey(properties);
        encoder = config.jwtEncoder(secretKey);

        decoder = config.jwtDecoder(
                secretKey,
                properties,
                new JwtIdentityValidator(memberRepository)
        );

        tokenService = new JwtTokenService(encoder, properties);
    }

    @Test
    @DisplayName("Leader AT는 role을 포함하고 authVersion 없이 검증된다")
    void leaderToken() {
        Jwt jwt = decoder.decode(
                tokenService.generateLeaderAccessToken(USER_ID)
        );

        assertEquals("7", jwt.getSubject());
        assertEquals("LEADER", jwt.getClaimAsString("role"));
        assertFalse(jwt.getClaims().containsKey("authVersion"));
        assertEquals(properties.issuer(), jwt.getClaimAsString("iss"));
        assertEquals(
                Duration.ofMinutes(30),
                Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())
        );

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("Member AT는 DB의 인증 버전과 참여 상태가 유효할 때 검증된다")
    void memberToken() {
        Member member = joinedMember(2);
        when(memberRepository.findById(USER_ID))
                .thenReturn(Optional.of(member));

        Jwt jwt = decoder.decode(
                tokenService.generateMemberAccessToken(USER_ID, 2)
        );

        assertEquals("7", jwt.getSubject());
        assertEquals("MEMBER", jwt.getClaimAsString("role"));
        assertInstanceOf(Number.class, jwt.getClaims().get("authVersion"));
        assertEquals(
                2L,
                ((Number) jwt.getClaims().get("authVersion")).longValue()
        );

        verify(memberRepository).findById(USER_ID);
    }

    @Test
    @DisplayName("기존 role 없는 토큰과 미정의 role을 거부한다")
    void rejectInvalidRole() {
        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(claims().build()))
        );

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        claims().claim("role", "ADMIN").build()
                ))
        );

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("숫자가 아니거나 양수가 아닌 subject를 거부한다")
    void rejectInvalidSubject() {
        for (String subject : new String[]{"abc", "0", "-1"}) {
            assertThrows(
                    BadJwtException.class,
                    () -> decoder.decode(sign(
                            claims().subject(subject)
                                    .claim("role", "LEADER")
                                    .build()
                    ))
            );
        }

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("Leader AT에 authVersion이 포함되면 거부한다")
    void rejectLeaderVersion() {
        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        claims().claim("role", "LEADER")
                                .claim("authVersion", 0)
                                .build()
                ))
        );

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("Member AT의 인증 버전이 누락되거나 자료형 및 값이 올바르지 않으면 거부한다")
    void rejectMalformedMemberVersion() {
        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        claims().claim("role", "MEMBER").build()
                ))
        );

        for (Object version : new Object[]{"0", -1, 1.5}) {
            assertThrows(
                    BadJwtException.class,
                    () -> decoder.decode(sign(
                            claims().claim("role", "MEMBER")
                                    .claim("authVersion", version)
                                    .build()
                    ))
            );
        }

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("PIN 재발급 등으로 인증 버전이 변경된 Member AT를 거부한다")
    void rejectOldMemberVersion() {
        Member member = joinedMember(1);
        when(memberRepository.findById(USER_ID))
                .thenReturn(Optional.of(member));

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(
                        tokenService.generateMemberAccessToken(USER_ID, 0)
                )
        );
    }

    @Test
    @DisplayName("존재하지 않거나 최초 참여하지 않은 Member를 거부한다")
    void rejectMissingOrNotJoinedMember() {
        when(memberRepository.findById(USER_ID))
                .thenReturn(
                        Optional.empty(),
                        Optional.of(mock(Member.class))
                );

        String token =
                tokenService.generateMemberAccessToken(USER_ID, 0);

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(token)
        );

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    @DisplayName("내보낸 Member와 스터디장의 Member 레코드를 거부한다")
    void rejectRemovedOrLeaderMember() {
        Member removed = joinedMember(0);
        when(removed.getRemovedAt()).thenReturn(Instant.now());

        Member leader = joinedMember(0);
        when(leader.getLeader()).thenReturn(mock(Leader.class));

        when(memberRepository.findById(USER_ID))
                .thenReturn(
                        Optional.of(removed),
                        Optional.of(leader)
                );

        String token =
                tokenService.generateMemberAccessToken(USER_ID, 0);

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(token)
        );

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    @DisplayName("기본 검증 실패 시 Member DB 조회를 하지 않는다")
    void rejectInvalidStandardClaimsBeforeDatabaseLookup() {
        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        claims().issuer("other-issuer")
                                .claim("role", "MEMBER")
                                .claim("authVersion", 0)
                                .build()
                ))
        );

        Instant now = Instant.now();

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        claims().issuedAt(now.minusSeconds(600))
                                .expiresAt(now.minusSeconds(300))
                                .claim("role", "MEMBER")
                                .claim("authVersion", 0)
                                .build()
                ))
        );

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(sign(
                        JwtClaimsSet.builder()
                                .issuer(properties.issuer())
                                .subject("7")
                                .claim("role", "MEMBER")
                                .claim("authVersion", 0)
                                .build()
                ))
        );

        verifyNoInteractions(memberRepository);
    }

    @Test
    @DisplayName("다른 서명 키로 발급한 토큰은 거부한다")
    void rejectDifferentSigningKey() {
        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);

        JwtConfig config = new JwtConfig();

        AuthProperties otherProperties = new AuthProperties(
                Base64.getEncoder().encodeToString(otherKey),
                properties.issuer(),
                properties.accessTokenExpiration(),
                properties.refreshTokenExpiration(),
                false,
                properties.frontendOrigin()
        );

        JwtEncoder otherEncoder =
                config.jwtEncoder(config.jwtSecretKey(otherProperties));

        String token = new JwtTokenService(otherEncoder, otherProperties)
                .generateLeaderAccessToken(USER_ID);

        assertThrows(
                BadJwtException.class,
                () -> decoder.decode(token)
        );

        verifyNoInteractions(memberRepository);
    }

    private Member joinedMember(int authVersion) {
        Member member = mock(Member.class);

        when(member.getJoinedAt()).thenReturn(Instant.now());
        when(member.getAuthVersion()).thenReturn(authVersion);

        return member;
    }

    private JwtClaimsSet.Builder claims() {
        Instant now = Instant.now();

        return JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(Long.toString(USER_ID))
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenExpiration()));
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256)
                                .type("JWT").build(),
                        claims
                )
        ).getTokenValue();
    }
}