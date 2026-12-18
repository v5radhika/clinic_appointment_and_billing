package com.radhika.clinic.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Simple sliding-window rate limiter for auth endpoints.
 * Allows N requests per window per IP+endpoint to prevent brute-force.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_REQUESTS = 10;
    private static final long WINDOW_SECONDS = 60;

    private final ConcurrentMap<String, Queue<Instant>> windows = new ConcurrentHashMap<>();

    private boolean tryConsume(String key) {
        Instant now = Instant.now();
        long cutoff = now.minusSeconds(WINDOW_SECONDS).getEpochSecond();
        Queue<Instant> timestamps = windows.computeIfAbsent(key, k -> new LinkedList<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peek().getEpochSecond() < cutoff) {
                timestamps.poll();
            }
            if (timestamps.size() >= MAX_REQUESTS) {
                return false;
            }
            timestamps.add(now);
            return true;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.contains("/api/v1/auth/")) {
            chain.doFilter(request, response);
            return;
        }
        String key = request.getRemoteAddr() + ":" + path;
        if (!tryConsume(key)) {
            response.setStatus(HttpServletResponse.SC_TOO_MANY_REQUESTS);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
