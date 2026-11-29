package com.senac.viajaapi;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class RateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    private static final int MAX_BUCKETS = 20_000;

    private final Map<Client, Window> windows = new HashMap<>();
    private final int requestsPerMinute;
    private final int authRequestsPerMinute;
    private long lastCleanup = System.nanoTime();

    RateLimitFilter(int requestsPerMinute, int authRequestsPerMinute) {
        if (requestsPerMinute < 1 || authRequestsPerMinute < 1) {
            throw new IllegalArgumentException("Rate limits must be positive");
        }
        this.requestsPerMinute = requestsPerMinute;
        this.authRequestsPerMinute = authRequestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return "OPTIONS".equals(request.getMethod())
                || path.startsWith("/swagger-ui/") || path.equals("/swagger-ui.html")
                || path.equals("/v3/api-docs") || path.startsWith("/v3/api-docs/")
                || path.equals("/billing/stripe/webhook");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        boolean auth = path.equals("/auth/login") || path.equals("/auth/signup");
        long retryAfter = consume(new Client(request.getRemoteAddr(), auth));
        if (retryAfter == 0) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader("Retry-After", Long.toString(retryAfter));
        RequestFailure.write(response, 429, "Too many requests");
    }

    private synchronized long consume(Client client) {
        long now = System.nanoTime();
        if (now - lastCleanup >= WINDOW) {
            windows.values().removeIf(window -> now - window.startedAt >= WINDOW);
            lastCleanup = now;
        }

        Window window = windows.get(client);
        if (window == null || now - window.startedAt >= WINDOW) {
            if (window == null && windows.size() >= MAX_BUCKETS) {
                return 60;
            }
            windows.put(client, new Window(now));
            return 0;
        }

        int limit = client.auth() ? authRequestsPerMinute : requestsPerMinute;
        if (window.count >= limit) {
            long remaining = WINDOW - (now - window.startedAt);
            return TimeUnit.NANOSECONDS.toSeconds(remaining - 1) + 1;
        }
        window.count++;
        return 0;
    }

    private record Client(String ip, boolean auth) {}

    private static final class Window {
        private final long startedAt;
        private int count = 1;

        private Window(long startedAt) {
            this.startedAt = startedAt;
        }
    }
}
