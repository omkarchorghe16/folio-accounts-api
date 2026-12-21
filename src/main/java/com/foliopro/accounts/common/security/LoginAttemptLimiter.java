package com.foliopro.accounts.common.security;

import com.foliopro.accounts.common.exception.TooManyAttemptsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing: after max-failed-attempts wrong passwords for one name within lock-minutes, that name
 * cannot sign in until the oldest failure is lock-minutes old. Kept in memory, so a restart forgets it.
 */
@Component
public class LoginAttemptLimiter {

    private final AuthProperties properties;
    private final Clock clock;
    private final Map<String, Deque<Instant>> failuresByName = new ConcurrentHashMap<>();

    public LoginAttemptLimiter(AuthProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /** @throws TooManyAttemptsException when the name is locked */
    public void checkAllowed(String name) {
        Deque<Instant> failures = failuresByName.get(name);
        if (failures == null) {
            return;
        }
        synchronized (failures) {
            dropOldFailures(failures);
            if (failures.size() >= properties.maxFailedAttempts()) {
                Duration wait = Duration.between(clock.instant(), failures.peekFirst().plus(lockDuration()));
                throw new TooManyAttemptsException(Math.max(wait.toSeconds(), 1));
            }
        }
    }

    public void recordFailure(String name) {
        Deque<Instant> failures = failuresByName.computeIfAbsent(name, key -> new ArrayDeque<>());
        synchronized (failures) {
            dropOldFailures(failures);
            failures.addLast(clock.instant());
        }
    }

    public void recordSuccess(String name) {
        failuresByName.remove(name);
    }

    /** True while {@link #checkAllowed} would refuse the name. */
    public boolean isLocked(String name) {
        Deque<Instant> failures = failuresByName.get(name);
        if (failures == null) {
            return false;
        }
        synchronized (failures) {
            dropOldFailures(failures);
            return failures.size() >= properties.maxFailedAttempts();
        }
    }

    private void dropOldFailures(Deque<Instant> failures) {
        Instant oldest = clock.instant().minus(lockDuration());
        while (!failures.isEmpty() && !failures.peekFirst().isAfter(oldest)) {
            failures.removeFirst();
        }
    }

    private Duration lockDuration() {
        return Duration.ofMinutes(properties.lockMinutes());
    }
}
