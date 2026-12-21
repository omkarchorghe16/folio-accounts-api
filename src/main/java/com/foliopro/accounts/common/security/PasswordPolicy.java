package com.foliopro.accounts.common.security;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The rules for a new password beyond the length and the letter-and-digit pattern that the request checks: it must fit
 * BCrypt (72 bytes), must not be one that people choose most often, and must not contain the person's email or name.
 * One place, so registration, a change, a reset and a recovery-code reset all agree.
 */
public final class PasswordPolicy {
    public static final int MAXIMUM_BYTES = 72;
    private static final int MINIMUM_WORD_LENGTH = 4;
    private static final Set<String> COMMON = loadCommon();

    private PasswordPolicy() {
    }

    /**
     * @param email     the account's email, or null when not known
     * @param firstName the person's first name, or null
     * @param lastName  the person's last name, or null
     * @return the problem to show on the password field, or empty when the password is acceptable
     */
    public static Optional<String> problemWith(String password, String email, String firstName, String lastName) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_BYTES) {
            return Optional.of("Use at most " + MAXIMUM_BYTES + " bytes");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (isCommon(lower)) {
            return Optional.of("This password is too common; choose one that is harder to guess");
        }
        String local = email == null || !email.contains("@") ? "" : email.substring(0, email.indexOf('@'));
        for (String word : new String[] {local, firstName, lastName}) {
            if (word != null && word.trim().length() >= MINIMUM_WORD_LENGTH
                    && lower.contains(word.trim().toLowerCase(Locale.ROOT))) {
                return Optional.of("Do not use your name or email in the password");
            }
        }
        return Optional.empty();
    }

    private static boolean isCommon(String lower) {
        if (COMMON.contains(lower)) {
            return true;
        }
        int end = lower.length();
        while (end > 0 && !Character.isLetter(lower.charAt(end - 1))) {
            end--;
        }
        return end > 0 && COMMON.contains(lower.substring(0, end));
    }

    private static Set<String> loadCommon() {
        try (InputStream stream = PasswordPolicy.class.getResourceAsStream("/common-passwords.txt")) {
            if (stream == null) {
                throw new IllegalStateException("common-passwords.txt is missing");
            }
            Set<String> words = new HashSet<>();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                reader.lines().map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("#"))
                        .forEach(words::add);
            }
            return Set.copyOf(words);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
