package org.exalt.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * Phase 7: full JWT issuer.
 *   - access tokens: short-lived (1h), used by the gateway filter.
 *   - refresh tokens: long-lived (7d), used by /auth/refresh to mint
 *     a new access token without re-asking for the password.
 *
 * Both kinds carry a "type" claim ("access" or "refresh") so the gateway
 * filter can reject refresh tokens used for API calls.
 */
@Component
public class JwtUtil {

    public static final String TYPE_ACCESS  = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessExpirationSeconds;
    private final long refreshExpirationSeconds;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expiration-seconds:3600}") long accessExpirationSeconds,
                   @Value("${jwt.refresh-expiration-seconds:604800}") long refreshExpirationSeconds) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationSeconds  = accessExpirationSeconds;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
    }

    public String generateAccess(String username, Long userId, String role) {
        return build(username, userId, role, TYPE_ACCESS, accessExpirationSeconds);
    }

    public String generateRefresh(String username, Long userId, String role) {
        return build(username, userId, role, TYPE_REFRESH, refreshExpirationSeconds);
    }

    private String build(String username, Long userId, String role, String type, long ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .claim("roles", List.of(role))
                .claim("type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttl)))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long accessExpirationSeconds() {
        return accessExpirationSeconds;
    }
}
