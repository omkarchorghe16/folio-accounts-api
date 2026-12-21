package com.foliopro.accounts.identity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * The recovery code: how it is made, how a typed one is read, and the hash that is stored instead of it. A code is 16
 * characters (80 random bits) shown in four groups, such as {@code K7QD-M2XP-9TBH-4WVE}. The alphabet leaves out the
 * characters that look alike (0 O 1 I), so a code written down on paper reads back without doubt. With 80 bits a plain
 * SHA-256 hash is enough: it cannot be guessed, only the sign-in limiter's attempt limit matters.
 */
public final class RecoveryCodes {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 16;
    private static final int GROUP = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private RecoveryCodes() {
    }

    /** A new code in its shown form, groups joined by hyphens. */
    public static String newCode() {
        StringBuilder code = new StringBuilder(LENGTH + LENGTH / GROUP);
        for (int index = 0; index < LENGTH; index++) {
            if (index > 0 && index % GROUP == 0) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    /** What a person typed, reduced to the 16 characters: spaces, hyphens and case do not matter. */
    public static String normalize(String typed) {
        StringBuilder kept = new StringBuilder(LENGTH);
        for (char letter : typed.toUpperCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(letter)) {
                kept.append(letter);
            }
        }
        return kept.toString();
    }

    /** The hash that is stored for a code, typed or shown. */
    public static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalize(code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is always available", exception);
        }
    }

    /** True when the typed code is the one whose hash is stored; the comparison takes the same time either way. */
    public static boolean matches(String typed, String storedHash) {
        byte[] left = hash(typed).getBytes(StandardCharsets.UTF_8);
        byte[] right = (storedHash == null ? "" : storedHash).getBytes(StandardCharsets.UTF_8);
        return storedHash != null && MessageDigest.isEqual(left, right);
    }
}
