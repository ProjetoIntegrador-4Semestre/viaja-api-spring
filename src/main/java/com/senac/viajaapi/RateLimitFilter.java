package com.senac.viajaapi;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

final class RateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    private static final int MAX_CLIENTS = 20_000;
    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/auth/login",
            "/auth/signup",
            "/auth/recovery",
            "/auth/reset",
            "/auth/google/start",
            "/auth/google/result"
    );

    private final Map<String, Window> windows = new HashMap<>();
    private final int requestsPerMinute;
    private final boolean trustForwardedHeaders;
    private long lastCleanup = System.nanoTime();

    RateLimitFilter(int requestsPerMinute, boolean trustForwardedHeaders) {
        if (requestsPerMinute < 1) {
            throw new IllegalArgumentException("Authentication rate limit must be positive");
        }
        this.requestsPerMinute = requestsPerMinute;
        this.trustForwardedHeaders = trustForwardedHeaders;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !PROTECTED_PATHS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfter = consume(clientAddress(request));
        if (retryAfter == 0) {
            chain.doFilter(request, response);
            return;
        }
        byte[] body = "{\"status\":\"error\",\"message\":\"Too many authentication requests\"}"
                .getBytes(StandardCharsets.UTF_8);
        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(retryAfter));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }

    private synchronized long consume(String client) {
        long now = System.nanoTime();
        if (now - lastCleanup >= WINDOW || windows.size() >= MAX_CLIENTS) {
            windows.values().removeIf(window -> now - window.startedAt >= WINDOW);
            lastCleanup = now;
        }

        Window window = windows.get(client);
        if (window == null || now - window.startedAt >= WINDOW) {
            if (window == null && windows.size() >= MAX_CLIENTS) {
                return 60;
            }
            windows.put(client, new Window(now));
            return 0;
        }
        if (window.count >= requestsPerMinute) {
            long remaining = WINDOW - (now - window.startedAt);
            return TimeUnit.NANOSECONDS.toSeconds(remaining - 1) + 1;
        }
        window.count++;
        return 0;
    }

    private String clientAddress(HttpServletRequest request) {
        if (trustForwardedHeaders) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null) {
                String candidate = forwarded.split(",", 2)[0].trim();
                if (isIpAddress(candidate)) {
                    return candidate;
                }
            }
        }
        return request.getRemoteAddr();
    }

    private static boolean isIpAddress(String value) {
        if (value.isEmpty() || value.length() > 64 || !value.matches("[0-9A-Fa-f:.]+")) {
            return false;
        }
        try {
            InetAddress.getByName(value);
            return true;
        } catch (UnknownHostException exception) {
            return false;
        }
    }

    private static final class Window {
        private final long startedAt;
        private int count = 1;

        private Window(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
