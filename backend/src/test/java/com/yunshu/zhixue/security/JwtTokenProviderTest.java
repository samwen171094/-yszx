package com.yunshu.zhixue.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties(
                new JwtProperties.Realm(
                        "test-portal-secret-at-least-32-bytes-long-0123456789",
                        "test-portal", Duration.ofHours(2), Duration.ofDays(14)),
                new JwtProperties.Realm(
                        "test-admin-secret-at-least-32-bytes-long-0123456789",
                        "test-admin", Duration.ofHours(2), Duration.ofDays(14))
        );
        provider = new JwtTokenProvider(properties);
    }

    @Test
    void portalAccessTokenShouldRoundTrip() {
        String token = provider.issueAccessToken(TokenAudience.PORTAL, 42L, "13800000000");

        JwtTokenProvider.ParsedToken parsed = provider.parse(token, TokenAudience.PORTAL);

        assertThat(parsed.userId()).isEqualTo(42L);
        assertThat(parsed.account()).isEqualTo("13800000000");
        assertThat(parsed.audience()).isEqualTo(TokenAudience.PORTAL);
        assertThat(parsed.tokenType()).isEqualTo("access");
        assertThat(parsed.jti()).isNotBlank();
    }

    @Test
    void tokenAudienceMustNotBeReusedAcrossEnds() {
        String portalToken = provider.issueAccessToken(TokenAudience.PORTAL, 1L, "student");

        assertThatThrownBy(() -> provider.parse(portalToken, TokenAudience.ADMIN))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void refreshTokenShouldBeMarkedAsRefresh() {
        String refreshToken = provider.issueRefreshToken(TokenAudience.ADMIN, 1L, "admin");

        JwtTokenProvider.ParsedToken parsed = provider.parse(refreshToken, TokenAudience.ADMIN);

        assertThat(parsed.tokenType()).isEqualTo("refresh");
    }

    @Test
    void tamperedTokenShouldBeRejected() {
        String token = provider.issueAccessToken(TokenAudience.PORTAL, 1L, "student");
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> provider.parse(tampered, TokenAudience.PORTAL))
                .isInstanceOf(JwtException.class);
    }
}
