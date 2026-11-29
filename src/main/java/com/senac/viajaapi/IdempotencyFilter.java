package com.senac.viajaapi;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class IdempotencyFilter extends OncePerRequestFilter {
    private static final String HEADER = "Idempotency-Key";
    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9._:-]{1,128}");
    private static final long TTL = TimeUnit.HOURS.toNanos(24);
    private static final int MAX_ENTRIES = 2_000;
    private static final int MAX_BODY_BYTES = 128 * 1024;
    private static final List<String> RESPONSE_HEADERS = List.of("Content-Type", "Location", "ETag", "Content-Language");

    private final Map<Key, Entry> entries = new HashMap<>();
    private long lastCleanup = System.nanoTime();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !"POST".equals(request.getMethod()) || request.getHeader(HEADER) == null
                || path.startsWith("/auth/") || path.startsWith("/maps/")
                || path.equals("/billing/stripe/webhook") || path.startsWith("/h2-console");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            chain.doFilter(request, response);
            return;
        }

        String value = request.getHeader(HEADER);
        if (!VALID_KEY.matcher(value).matches()) {
            RequestFailure.write(response, 400, "Invalid Idempotency-Key");
            return;
        }

        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            RequestFailure.write(response, 413, "Request body too large for Idempotency-Key");
            return;
        }

        Key key = new Key(auth.getName(), request.getRequestURI(), value);
        Fingerprint fingerprint = new Fingerprint(request.getQueryString(), request.getContentType(), hash(body));
        Entry pending = new Entry(fingerprint, null, 0);
        Entry existing = reserve(key, pending);
        if (existing == pending) {
            response.setHeader("Retry-After", "60");
            RequestFailure.write(response, 503, "Idempotency storage is full");
        } else if (existing != null) {
            replay(response, fingerprint, existing);
        } else {
            execute(new ReplayableRequest(request, body), response, chain, key, pending);
        }
    }

    private synchronized Entry reserve(Key key, Entry pending) {
        long now = System.nanoTime();
        if (now - lastCleanup >= TimeUnit.MINUTES.toNanos(1) || entries.size() >= MAX_ENTRIES) {
            entries.values().removeIf(entry -> entry.expired(now));
            lastCleanup = now;
        }
        Entry existing = entries.get(key);
        if (existing != null && !existing.expired(now)) {
            return existing;
        }
        if (existing == null && entries.size() >= MAX_ENTRIES) {
            return pending;
        }
        entries.put(key, pending);
        return null;
    }

    private void execute(HttpServletRequest request, HttpServletResponse response, FilterChain chain, Key key, Entry pending)
            throws ServletException, IOException {
        ContentCachingResponseWrapper captured = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(request, captured);
            int status = captured.getStatus();
            if (status >= 200 && status < 300) {
                Map<String, List<String>> headers = new HashMap<>();
                for (String name : RESPONSE_HEADERS) {
                    List<String> values = List.copyOf(captured.getHeaders(name));
                    if (!values.isEmpty()) {
                        headers.put(name, values);
                    }
                }
                byte[] body = captured.getContentSize() <= MAX_BODY_BYTES ? captured.getContentAsByteArray() : null;
                SavedResponse saved = new SavedResponse(status, headers, body);
                synchronized (this) {
                    entries.put(key, new Entry(pending.fingerprint(), saved, System.nanoTime()));
                }
            }
            captured.copyBodyToResponse();
        } finally {
            synchronized (this) {
                entries.remove(key, pending);
            }
        }
    }

    private void replay(HttpServletResponse response, Fingerprint fingerprint, Entry existing) throws IOException {
        if (!existing.fingerprint().equals(fingerprint)) {
            RequestFailure.write(response, 409, "Idempotency-Key already used with a different request");
            return;
        }
        SavedResponse saved = existing.response();
        if (saved == null) {
            RequestFailure.write(response, 409, "Request with this Idempotency-Key is in progress");
            return;
        }
        if (saved.body() == null) {
            RequestFailure.write(response, 409, "Original response is too large to replay");
            return;
        }
        response.setStatus(saved.status());
        saved.headers().forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
        response.setContentLength(saved.body().length);
        if (saved.body().length > 0) {
            response.getOutputStream().write(saved.body());
        }
    }

    private static String hash(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private record Key(String username, String path, String value) {}

    private record Fingerprint(String query, String contentType, String bodyHash) {}

    private record SavedResponse(int status, Map<String, List<String>> headers, byte[] body) {}

    private record Entry(Fingerprint fingerprint, SavedResponse response, long completedAt) {
        private boolean expired(long now) {
            return response != null && now - completedAt >= TTL;
        }
    }
}
