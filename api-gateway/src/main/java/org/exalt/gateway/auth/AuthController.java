package org.exalt.gateway.auth;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.exalt.gateway.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Full Phase 7 auth surface:
 *   POST /auth/register   — create an account, returns 201
 *   POST /auth/login      — verify password, returns access + refresh tokens
 *   POST /auth/refresh    — exchange refresh token for a new access token
 *
 * The gateway's JwtAuthenticationFilter validates the access token on every
 * inbound request and forwards user identity downstream via headers.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtUtil jwtUtil;
    private final UserStore userStore;

    @PostMapping("/register")
    public Mono<ResponseEntity<Map<String, Object>>> register(@RequestBody RegisterRequest req) {
        return Mono.fromCallable(() -> userStore.register(
                        req.username(),
                        req.password(),
                        req.role() == null ? "PATIENT" : req.role()))
                .map(user -> ResponseEntity.status(HttpStatus.CREATED).body(Map.<String, Object>of(
                        "userId", user.id(),
                        "username", user.username(),
                        "role", user.role())))
                .onErrorResume(IllegalArgumentException.class, ex -> Mono.just(
                        ResponseEntity.status(HttpStatus.CONFLICT).body(Map.<String, Object>of(
                                "error", "USERNAME_TAKEN", "message", ex.getMessage()))));
    }

    @PostMapping("/login")
    public Mono<ResponseEntity<Map<String, Object>>> login(@RequestBody LoginRequest req) {
        return Mono.fromCallable(() -> userStore.authenticate(req.username(), req.password()))
                .map(opt -> opt
                        .map(user -> ResponseEntity.ok(Map.<String, Object>of(
                                "tokenType", "Bearer",
                                "accessToken", jwtUtil.generateAccess(user.username(), user.id(), user.role()),
                                "refreshToken", jwtUtil.generateRefresh(user.username(), user.id(), user.role()),
                                "expiresIn", jwtUtil.accessExpirationSeconds(),
                                "subject", user.username(),
                                "role", user.role())))
                        .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                                Map.<String, Object>of("error", "INVALID_CREDENTIALS"))));
    }

    @PostMapping("/refresh")
    public Mono<ResponseEntity<Map<String, Object>>> refresh(@RequestBody RefreshRequest req) {
        return Mono.fromCallable(() -> {
                    Claims claims = jwtUtil.parse(req.refreshToken());
                    if (!JwtUtil.TYPE_REFRESH.equals(claims.get("type"))) {
                        throw new IllegalArgumentException("not a refresh token");
                    }
                    String username = claims.getSubject();
                    Number userId   = (Number) claims.get("userId");
                    @SuppressWarnings("unchecked")
                    java.util.List<String> roles = claims.get("roles", java.util.List.class);
                    String role = (roles == null || roles.isEmpty()) ? "PATIENT" : roles.get(0);
                    return jwtUtil.generateAccess(username, userId.longValue(), role);
                })
                .map(token -> ResponseEntity.ok(Map.<String, Object>of(
                        "tokenType", "Bearer",
                        "accessToken", token,
                        "expiresIn", jwtUtil.accessExpirationSeconds())))
                .onErrorResume(ex -> Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                        Map.<String, Object>of("error", "INVALID_REFRESH_TOKEN", "message", ex.getMessage()))));
    }

    public record RegisterRequest(String username, String password, String role) {}
    public record LoginRequest(String username, String password) {}
    public record RefreshRequest(String refreshToken) {}
}
