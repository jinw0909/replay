package com.replay.global.security;

import com.replay.global.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Component
public class RegistrationRateLimiter {

    private static final int MAX_REQUESTS = 5;

    private static final Duration WINDOW =
            Duration.ofMinutes(10);

    private static final int MAX_TRACKED_IPS = 10_000;

    private final Map<String, Attempt> attempts =
            new HashMap<>();

    public synchronized void check(String ipAddress) {

        Instant now = Instant.now();

        attempts.entrySet().removeIf(entry ->
                !entry.getValue().expiresAt().isAfter(now)
        );

        Attempt attempt = attempts.get(ipAddress);

        if (attempt == null) {

            if (attempts.size() >= MAX_TRACKED_IPS) {
                throw rateLimitExceeded();
            }

            attempts.put(
                    ipAddress,
                    new Attempt(1, now.plus(WINDOW))
            );

            return;
        }

        if (attempt.count() >= MAX_REQUESTS) {
            throw rateLimitExceeded();
        }

        attempts.put(
                ipAddress,
                new Attempt(
                        attempt.count() + 1,
                        attempt.expiresAt()
                )
        );
    }

    private ApiException rateLimitExceeded() {

        return new ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "error.registration.rateLimit"
        );
    }

    private record Attempt(
            int count,
            Instant expiresAt
    ) {
    }
}