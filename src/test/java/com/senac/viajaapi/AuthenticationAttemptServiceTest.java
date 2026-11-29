package com.senac.viajaapi;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthenticationAttemptServiceTest {
    @Test
    void limitsEachAuthenticationFlowIndependentlyByClientAddress() {
        MutableClock clock = new MutableClock();
        AuthenticationAttemptService service = new AuthenticationAttemptService(2, 3, 3, clock);
        MockHttpServletRequest request = request("198.51.100.10");

        service.checkLogin(request, "person@example.com");
        service.checkLogin(request, "person@example.com");
        AuthenticationRateLimitException blocked = assertThrows(AuthenticationRateLimitException.class,
                () -> service.checkLogin(request, "person@example.com"));

        assertEquals(60, blocked.getRetryAfterSeconds());
        assertDoesNotThrow(() -> service.checkSignup(request));
        clock.advance(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> service.checkLogin(request, "person@example.com"));
    }

    @Test
    void blocksRepeatedFailuresAcrossDifferentClientAddressesAndClearsOnSuccess() {
        MutableClock clock = new MutableClock();
        AuthenticationAttemptService service = new AuthenticationAttemptService(10, 2, 3, clock);
        String email = "Person@Example.com";

        service.checkLogin(request("198.51.100.10"), email);
        service.recordLoginFailure(email);
        service.checkLogin(request("198.51.100.11"), email);
        service.recordLoginFailure(email);

        assertThrows(AuthenticationRateLimitException.class,
                () -> service.checkLogin(request("198.51.100.12"), email));
        service.recordLoginSuccess(email);
        assertDoesNotThrow(() -> service.checkLogin(request("198.51.100.12"), email));
    }

    @Test
    void keepsRecoveryLimitSeparateAndReturnsRemainingWait() {
        MutableClock clock = new MutableClock();
        AuthenticationAttemptService service = new AuthenticationAttemptService(10, 3, 2, clock);
        MockHttpServletRequest request = request("198.51.100.10");

        service.checkRecovery(request, "person@example.com");
        clock.advance(Duration.ofMinutes(10));
        service.checkRecovery(request, "person@example.com");
        AuthenticationRateLimitException blocked = assertThrows(AuthenticationRateLimitException.class,
                () -> service.checkRecovery(request, "person@example.com"));

        assertEquals(3_000, blocked.getRetryAfterSeconds());
    }

    private static MockHttpServletRequest request(String address) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(address);
        return request;
    }

    private static final class MutableClock extends Clock {
        private Instant current = Instant.parse("2026-11-29T12:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }

        void advance(Duration duration) {
            current = current.plus(duration);
        }
    }
}
