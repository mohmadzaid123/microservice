package org.exalt.appointment.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.time.Duration;

/**
 * Phase 7.5: idempotency keys.
 *
 * Behaviour for POST /api/appointments only:
 *   - No Idempotency-Key header  -> normal processing.
 *   - Header present, key in Redis -> return the cached response (no DB write).
 *   - Header present, key new    -> process, cache the response body for 24h.
 *
 * Without this, a retried booking (network hiccup, user double-click) creates
 * two appointments. With this, the second call gets the same response and
 * the DB has exactly one row.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String HEADER = "Idempotency-Key";
    private static final String PREFIX = "idempotency:appointment:";
    private static final Duration TTL  = Duration.ofHours(24);

    private final StringRedisTemplate redis;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        if (!isAppointmentPost(request)) {
            chain.doFilter(request, response);
            return;
        }
        String key = request.getHeader(HEADER);
        if (key == null || key.isBlank()) {
            chain.doFilter(request, response);
            return;
        }

        String redisKey = PREFIX + key;
        String cached = redis.opsForValue().get(redisKey);
        if (cached != null) {
            log.info("idempotent replay for key={}", key);
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/json");
            response.getWriter().write(cached);
            response.getWriter().flush();
            return;
        }

        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, wrapper);

        if (wrapper.getStatus() >= 200 && wrapper.getStatus() < 300) {
            String body = new String(wrapper.getContentAsByteArray());
            redis.opsForValue().set(redisKey, body, TTL);
        }
        wrapper.copyBodyToResponse();
    }

    private boolean isAppointmentPost(HttpServletRequest req) {
        return HttpMethod.POST.matches(req.getMethod())
                && "/api/appointments".equals(req.getRequestURI());
    }
}
