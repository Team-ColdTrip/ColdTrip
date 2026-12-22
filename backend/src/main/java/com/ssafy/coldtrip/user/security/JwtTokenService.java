package com.ssafy.coldtrip.user.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.dto.TokenResponse;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenService {

    private static final String ISSUER = "coldtrip";
    private static final Duration LIFETIME = Duration.ofMinutes(30);
    private static final OAuth2Error INVALID_TOKEN = new OAuth2Error("invalid_token");

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtTokenService(@Value("${coldtrip.security.jwt.secret}") String secret, UserMapper users) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secret.isBlank() || bytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        }
        var key = new SecretKeySpec(bytes, "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

        var jwtDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(ISSUER),
                new JwtTimestampValidator(Duration.ZERO),
                JwtTokenService::validateClaims));
        this.decoder = token -> {
            var jwt = jwtDecoder.decode(token);
            Number version = jwt.getClaim("ver");
            if (!users.isActive(memberId(jwt), version == null ? 0L : version.longValue())) {
                throw new BadJwtException("Member is no longer active");
            }
            return jwt;
        };
    }

    public TokenResponse issue(User user) {
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(LIFETIME);
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .claim("ver", user.getAuthVersion())
                .claim("roles", List.of("ROLE_" + user.getRole().toUpperCase(java.util.Locale.ROOT)))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var jwt = encoder.encode(JwtEncoderParameters.from(header, claims));
        return new TokenResponse(jwt.getTokenValue(), expiresAt);
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    public static long memberId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    private static OAuth2TokenValidatorResult validateClaims(Jwt jwt) {
        try {
            if (memberId(jwt) > 0 && jwt.getIssuedAt() != null && jwt.getExpiresAt() != null
                    && !jwt.getIssuedAt().isAfter(Instant.now()) && jwt.getExpiresAt().isAfter(jwt.getIssuedAt())) {
                return OAuth2TokenValidatorResult.success();
            }
        } catch (NumberFormatException exception) {
            return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
        }
        return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
    }
}
