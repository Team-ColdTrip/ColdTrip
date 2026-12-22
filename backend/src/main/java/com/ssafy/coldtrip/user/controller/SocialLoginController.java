package com.ssafy.coldtrip.user.controller;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.user.dto.TokenResponse;
import com.ssafy.coldtrip.user.oauth.SocialLoginClient;
import com.ssafy.coldtrip.user.oauth.SocialProvider;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import com.ssafy.coldtrip.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.WebUtils;

@RestController
@RequestMapping("/api/auth")
public class SocialLoginController {

    private static final Logger LOG = LoggerFactory.getLogger(SocialLoginController.class);
    private static final String PENDING_LOGIN = SocialLoginController.class.getName() + ".PENDING_LOGIN";
    private static final String PENDING_EXCHANGE = SocialLoginController.class.getName() + ".PENDING_EXCHANGE";
    private static final Duration EXCHANGE_LIFETIME = Duration.ofMinutes(1);
    private static final Duration STATE_LIFETIME = Duration.ofMinutes(5);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SocialLoginClient client;
    private final UserService users;
    private final JwtTokenService tokens;

    public SocialLoginController(SocialLoginClient client, UserService users, JwtTokenService tokens) {
        this.client = client;
        this.users = users;
        this.tokens = tokens;
    }

    @GetMapping("/csrf")
    public ApiResponse<CsrfResponse> csrf(CsrfToken token) {
        return new ApiResponse<>(new CsrfResponse(token.getHeaderName(), token.getToken()));
    }

    @GetMapping("/social/providers")
    public ApiResponse<List<String>> providers() {
        return new ApiResponse<>(Arrays.stream(SocialProvider.values())
                .filter(client::enabled).map(SocialProvider::key).toList());
    }

    @PostMapping("/social/{key}/start")
    public ApiResponse<AuthorizationResponse> start(@PathVariable String key, HttpServletRequest request) {
        SocialProvider provider = SocialProvider.fromKey(key);
        if (provider == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "지원하지 않는 소셜 로그인입니다.");
        }
        if (!client.enabled(provider)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "아직 연결되지 않은 로그인입니다.");
        }

        String state = randomToken();
        String verifier = provider == SocialProvider.GOOGLE ? randomToken() : null;
        var session = request.getSession();
        synchronized (WebUtils.getSessionMutex(session)) {
            session.removeAttribute(PENDING_EXCHANGE);
            Map<String, PendingLogin> pendingLogins = pendingLogins(session);
            pendingLogins.put(state, new PendingLogin(provider, state, verifier, Instant.now()));
            while (pendingLogins.size() > 5) {
                pendingLogins.remove(pendingLogins.keySet().iterator().next());
            }
            session.setAttribute(PENDING_LOGIN, pendingLogins);
        }
        return new ApiResponse<>(new AuthorizationResponse(client.authorizationUri(provider, state, verifier)));
    }

    @GetMapping("/social/{key}/callback")
    public ResponseEntity<Void> callback(@PathVariable String key, @RequestParam(required = false) String state,
            @RequestParam(required = false) String code, @RequestParam(required = false) String error,
            HttpServletRequest request) {
        SocialProvider provider = SocialProvider.fromKey(key);
        HttpSession session = request.getSession(false);
        PendingLogin pending = consume(session, provider, state);
        if (pending == null) {
            return redirect("/login?social=expired");
        }
        if (!client.enabled(provider)) {
            return redirect("/login?social=failed");
        }
        if ("access_denied".equals(error)) {
            return redirect("/login?social=cancelled");
        }
        if (error != null || code == null || code.isBlank()) {
            LOG.warn("OAuth callback failed: provider={}, errorPresent={}", provider, error != null);
            return redirect("/login?social=failed");
        }

        try {
            var profile = client.login(provider, code, state, pending.verifier());
            var user = users.socialLogin(key, profile.subject(), profile.name());
            request.changeSessionId();
            String exchangeCode = randomToken();
            synchronized (WebUtils.getSessionMutex(session)) {
                session.setAttribute(PENDING_EXCHANGE, new PendingExchange(exchangeCode, user.getId(), Instant.now()));
            }
            return redirect("/login#socialCode=" + exchangeCode);
        } catch (RestClientException exception) {
            return redirect("/login?social=failed");
        }
    }

    @PostMapping("/social/exchange")
    public ApiResponse<TokenResponse> exchange(@RequestBody ExchangeRequest body, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || body.code() == null) {
            throw invalidExchange();
        }
        PendingExchange pending;
        synchronized (WebUtils.getSessionMutex(session)) {
            if (!(session.getAttribute(PENDING_EXCHANGE) instanceof PendingExchange exchange)
                    || !exchange.code().equals(body.code())) {
                throw invalidExchange();
            }
            session.removeAttribute(PENDING_EXCHANGE);
            pending = exchange;
        }
        if (!pending.issuedAt().plus(EXCHANGE_LIFETIME).isAfter(Instant.now())) {
            throw invalidExchange();
        }
        return new ApiResponse<>(tokens.issue(users.profile(pending.memberId())));
    }

    private static ResponseStatusException invalidExchange() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "소셜 로그인 확인이 만료되었습니다.");
    }

    private static PendingLogin consume(HttpSession session, SocialProvider provider, String state) {
        if (session == null || provider == null || state == null) {
            LOG.warn("OAuth callback rejected: provider={}, sessionPresent={}, statePresent={}",
                    provider, session != null, state != null);
            return null;
        }

        synchronized (WebUtils.getSessionMutex(session)) {
            Map<String, PendingLogin> pendingLogins = pendingLogins(session);
            PendingLogin pending = pendingLogins.remove(state);
            session.setAttribute(PENDING_LOGIN, pendingLogins);
            if (pending == null || pending.provider() != provider) {
                LOG.warn("OAuth callback rejected: provider={}, no matching login request in session", provider);
                return null;
            }
            if (!pending.issuedAt().plus(STATE_LIFETIME).isAfter(Instant.now())) {
                LOG.warn("OAuth callback rejected: provider={}, login request expired", provider);
                return null;
            }
            return pending;
        }
    }

    private static Map<String, PendingLogin> pendingLogins(HttpSession session) {
        var result = new LinkedHashMap<String, PendingLogin>();
        if (session.getAttribute(PENDING_LOGIN) instanceof Map<?, ?> stored) {
            stored.forEach((key, value) -> {
                if (key instanceof String state && value instanceof PendingLogin pending) {
                    result.put(state, pending);
                }
            });
        }
        return result;
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static ResponseEntity<Void> redirect(String path) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(path)).build();
    }

    public record AuthorizationResponse(URI authorizationUrl) {
    }

    public record CsrfResponse(String headerName, String token) {
    }

    public record ExchangeRequest(String code) {
        @Override
        public String toString() {
            return "ExchangeRequest[redacted]";
        }
    }

    private record PendingExchange(String code, long memberId, Instant issuedAt) {
    }

    private record PendingLogin(SocialProvider provider, String state, String verifier, Instant issuedAt) {
    }
}
