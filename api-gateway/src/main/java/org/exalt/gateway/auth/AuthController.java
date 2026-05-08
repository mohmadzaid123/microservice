package org.exalt.gateway.auth;

import lombok.RequiredArgsConstructor;
import org.exalt.gateway.security.JwtUtil;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * Phase 3 stub for issuing tokens so the JwtAuthenticationFilter has something
 * to validate. Phase 7 replaces this with a real auth-service that validates
 * username/password against a user store, returns access + refresh tokens, and
 * supports /auth/refresh and /auth/register.
 *
 * For now: any username produces a valid JWT, role defaults to PATIENT.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtUtil jwtUtil;

    @PostMapping("/login")
    public Mono<Map<String, Object>> login(@RequestBody LoginRequest req) {
        String username = req.username() == null ? "anonymous" : req.username();
        String role     = req.role()     == null ? "PATIENT"   : req.role();
        Long userId     = req.userId()   == null ? 1L          : req.userId();

        String token = jwtUtil.generate(username, userId, role);
        return Mono.just(Map.of(
                "token", token,
                "tokenType", "Bearer",
                "expiresIn", 3600,
                "subject", username,
                "role", role));
    }

    public record LoginRequest(String username, String password, String role, Long userId) {}
}
