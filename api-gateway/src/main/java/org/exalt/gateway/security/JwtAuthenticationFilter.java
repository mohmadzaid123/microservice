package org.exalt.gateway.security;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Global gateway filter. Runs on every request before routing:
 *   1. Lets whitelisted paths through (auth, actuator, fallback).
 *   2. Otherwise requires a Bearer JWT in the Authorization header.
 *   3. On valid token: adds X-User-Id and X-User-Role headers and forwards.
 *      Downstream services trust these headers; they don't re-validate the JWT.
 *   4. On missing / invalid token: rejects with 401, downstream is never reached.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final JwtUtil jwtUtil;

    private static final List<String> WHITELIST = List.of(
            "/auth/", "/actuator/", "/fallback/");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (WHITELIST.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.debug("blocking unauthenticated request to {}", path);
            return unauthorized(exchange);
        }

        try {
            Claims claims = jwtUtil.parse(authHeader.substring("Bearer ".length()));
            Object userId = claims.get("userId");
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            String role = (roles == null || roles.isEmpty()) ? "ANONYMOUS" : roles.get(0);

            ServerHttpRequest mutated = exchange.getRequest().mutate()
                    .header("X-User-Id", String.valueOf(userId))
                    .header("X-User-Role", role)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception ex) {
            log.debug("rejecting invalid token on {}: {}", path, ex.getMessage());
            return unauthorized(exchange);
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    /** Run this filter before the rate limiter so X-User-Id is set first. */
    @Override
    public int getOrder() {
        return -100;
    }
}
