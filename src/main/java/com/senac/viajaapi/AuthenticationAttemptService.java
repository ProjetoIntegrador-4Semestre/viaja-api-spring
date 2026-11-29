package com.senac.viajaapi;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
final class AuthenticationAttemptService {
    private static final Duration REQUEST_WINDOW = Duration.ofMinutes(1);
    private static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    private static final Duration RECOVERY_WINDOW = Duration.ofHours(1);
    private static final int MAX_TRACKED_KEYS = 20_000;

    private final Map<AttemptKey, Deque<Instant>> requestAttempts = boundedMap();
    private final Map<String, Deque<Instant>> loginFailures = boundedMap();
    private final Map<String, Deque<Instant>> recoveryAttempts = boundedMap();
    private final int requestsPerMinute;
    private final int loginFailuresPerWindow;
    private final int recoveryRequestsPerHour;
    private final Clock clock;

    @Autowired
    AuthenticationAttemptService(
            @Value("${viaja.auth-attempts.requests-per-minute}") int requestsPerMinute,
            @Value("${viaja.auth-attempts.login-failures-per-15-minutes}") int loginFailuresPerWindow,
            @Value("${viaja.auth-attempts.recovery-requests-per-hour}") int recoveryRequestsPerHour) {
        this(requestsPerMinute, loginFailuresPerWindow, recoveryRequestsPerHour, Clock.systemUTC());
    }

    AuthenticationAttemptService(int requestsPerMinute, int loginFailuresPerWindow,
            int recoveryRequestsPerHour, Clock clock) {
        if (requestsPerMinute < 1 || loginFailuresPerWindow < 1 || recoveryRequestsPerHour < 1) {
            throw new IllegalArgumentException("Authentication attempt limits must be positive");
        }
        this.requestsPerMinute = requestsPerMinute;
        this.loginFailuresPerWindow = loginFailuresPerWindow;
        this.recoveryRequestsPerHour = recoveryRequestsPerHour;
        this.clock = clock;
    }

    synchronized void checkLogin(HttpServletRequest request, String email) {
        consumeRequest(AuthenticationFlow.LOGIN, request);
        requireAvailable(loginFailures, normalize(email), loginFailuresPerWindow, FAILURE_WINDOW, false);
    }

    synchronized void recordLoginFailure(String email) {
        record(loginFailures, normalize(email), FAILURE_WINDOW);
    }

    synchronized void recordLoginSuccess(String email) {
        loginFailures.remove(normalize(email));
    }

    synchronized void checkSignup(HttpServletRequest request) {
        consumeRequest(AuthenticationFlow.SIGNUP, request);
    }

    synchronized void checkRecovery(HttpServletRequest request, String email) {
        consumeRequest(AuthenticationFlow.RECOVERY, request);
        requireAvailable(recoveryAttempts, normalize(email), recoveryRequestsPerHour, RECOVERY_WINDOW, true);
    }

    synchronized void checkReset(HttpServletRequest request) {
        consumeRequest(AuthenticationFlow.RESET, request);
    }

    synchronized void checkGoogleStart(HttpServletRequest request) {
        consumeRequest(AuthenticationFlow.GOOGLE_START, request);
    }

    private void consumeRequest(AuthenticationFlow flow, HttpServletRequest request) {
        AttemptKey key = new AttemptKey(flow, request.getRemoteAddr());
        requireAvailable(requestAttempts, key, requestsPerMinute, REQUEST_WINDOW, true);
    }

    private <K> void requireAvailable(Map<K, Deque<Instant>> attempts, K key, int limit,
            Duration window, boolean recordAttempt) {
        Instant now = clock.instant();
        Deque<Instant> timestamps = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        prune(timestamps, now.minus(window));
        if (timestamps.size() >= limit) {
            long retryAfter = Duration.between(now, timestamps.getFirst().plus(window)).getSeconds();
            throw new AuthenticationRateLimitException(Math.max(1, retryAfter));
        }
        if (recordAttempt) {
            timestamps.addLast(now);
        }
    }

    private <K> void record(Map<K, Deque<Instant>> attempts, K key, Duration window) {
        Instant now = clock.instant();
        Deque<Instant> timestamps = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        prune(timestamps, now.minus(window));
        timestamps.addLast(now);
    }

    private static void prune(Deque<Instant> timestamps, Instant threshold) {
        while (!timestamps.isEmpty() && !timestamps.getFirst().isAfter(threshold)) {
            timestamps.removeFirst();
        }
    }

    private static String normalize(String identity) {
        return identity.trim().toLowerCase(Locale.ROOT);
    }

    private static <K> Map<K, Deque<Instant>> boundedMap() {
        return new LinkedHashMap<>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Deque<Instant>> eldest) {
                return size() > MAX_TRACKED_KEYS;
            }
        };
    }

    private enum AuthenticationFlow {
        LOGIN,
        SIGNUP,
        RECOVERY,
        RESET,
        GOOGLE_START
    }

    private record AttemptKey(AuthenticationFlow flow, String clientAddress) {}
}
