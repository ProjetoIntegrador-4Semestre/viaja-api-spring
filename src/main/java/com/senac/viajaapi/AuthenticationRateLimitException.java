package com.senac.viajaapi;

final class AuthenticationRateLimitException extends RuntimeException {
    private final long retryAfterSeconds;

    AuthenticationRateLimitException(long retryAfterSeconds) {
        super("Too many authentication attempts");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
