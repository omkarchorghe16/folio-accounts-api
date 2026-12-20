package com.foliopro.accounts.common.security;

import com.foliopro.accounts.common.exception.TooManyAttemptsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptLimiterTest {

    private static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-12-18T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override public Instant instant() {
            return now;
        }
    }

    private final MovingClock clock = new MovingClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(
            new AuthProperties("x", 15, 30, 3, 10, "admin", "admin", "", ""), clock);

    @Test
    void lockedAfterTheAllowedFailuresAndFreeAgainOnceTheOldestIsOldEnough() {
        for (int attempt = 0; attempt < 3; attempt++) {
            limiter.checkAllowed("a@example.com");
            limiter.recordFailure("a@example.com");
            clock.advance(Duration.ofMinutes(1));
        }

        assertThatThrownBy(() -> limiter.checkAllowed("a@example.com"))
                .isInstanceOfSatisfying(TooManyAttemptsException.class,
                        exception -> assertThat(exception.getRetryAfterSeconds()).isEqualTo(7 * 60));
        clock.advance(Duration.ofMinutes(7));
        assertThatCode(() -> limiter.checkAllowed("a@example.com")).doesNotThrowAnyException();
    }

    @Test
    void aSuccessClearsTheCountAndOtherNamesAreNotAffected() {
        limiter.recordFailure("a@example.com");
        limiter.recordFailure("a@example.com");
        limiter.recordSuccess("a@example.com");
        limiter.recordFailure("a@example.com");

        assertThatCode(() -> limiter.checkAllowed("a@example.com")).doesNotThrowAnyException();
        for (int attempt = 0; attempt < 3; attempt++) {
            limiter.recordFailure("b@example.com");
        }
        assertThatCode(() -> limiter.checkAllowed("a@example.com")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkAllowed("b@example.com")).isInstanceOf(TooManyAttemptsException.class);
    }
}
