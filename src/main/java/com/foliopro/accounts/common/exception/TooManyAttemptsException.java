package com.foliopro.accounts.common.exception;

/** Too many wrong passwords or too many requests for one name; answered with 429, {@code Retry-After} and the wait in the text. */
public class TooManyAttemptsException extends RuntimeException {
    private final long retryAfterSeconds;

    public TooManyAttemptsException(long retryAfterSeconds) {
        super("Too many attempts. Try again in " + describeWait(retryAfterSeconds) + ".");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /** Seconds up to a minute and a half, else whole minutes (rounded up). */
    static String describeWait(long seconds) {
        if (seconds <= 90) {
            return seconds + (seconds == 1 ? " second" : " seconds");
        }
        long minutes = (seconds + 59) / 60;
        return minutes + (minutes == 1 ? " minute" : " minutes");
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
