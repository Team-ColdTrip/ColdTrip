package com.ssafy.coldtrip.global.config;

import java.io.IOException;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import java.util.List;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class SecurityConfig {

    /** 문서 조회만 허용한다. 실제 API 요청은 기존 인증 체인이 처리한다. */
    @Bean
    @Order(1)
    @Profile("swagger")
    public SecurityFilterChain swaggerFilterChain(HttpSecurity http) {
        return http
                .securityMatcher("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**",
                        "/v3/api-docs.yaml")
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/**").permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, JwtTokenService tokens, ObjectMapper json) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        var socialCsrf = new OrRequestMatcher(
                paths.matcher(HttpMethod.POST, "/api/auth/social/*/start"),
                paths.matcher(HttpMethod.POST, "/api/auth/social/exchange"));
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            response.setHeader("WWW-Authenticate", "Bearer");
            writeError(response, json, HttpStatus.UNAUTHORIZED, "ERR_UNAUTHORIZED", "유효한 인증이 필요합니다.");
        };

        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(socialCsrf))
                .headers(headers -> headers.referrerPolicy(policy -> policy.policy(ReferrerPolicy.NO_REFERRER)))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health/**", "/api/auth/csrf",
                                "/api/auth/social/providers", "/api/auth/social/*/callback",
                                "/api/v1/places", "/api/v1/places/*", "/api/v1/places/*/assessment",
                                "/api/v1/place-reviews", "/api/v1/place-reviews/summary", "/api/v1/place-reviews/places",
                                "/api/v1/hotplaces", "/api/v1/hotplaces/*",
                                "/api/v1/notices", "/api/v1/notices/*", "/api/v1/news").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/notices").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/notices/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/notices/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/quick-setup", "/api/v1/places/resolve", "/api/auth/signup", "/api/auth/login",
                                "/api/auth/social/*/start", "/api/auth/social/exchange").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint(unauthorized)
                        .jwt(jwt -> jwt.decoder(tokens.decoder()).jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler((request, response, exception) -> writeError(
                                response, json, HttpStatus.FORBIDDEN, "ERR_FORBIDDEN", "요청에 접근할 수 없습니다.")))
                .build();
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles == null) return List.of();
            return roles.stream().map(SimpleGrantedAuthority::new)
                    .map(authority -> (GrantedAuthority) authority).toList();
        });
        return converter;
    }

    private static void writeError(HttpServletResponse response, ObjectMapper json, HttpStatus status,
            String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new ErrorResponse(code, message));
    }
}
