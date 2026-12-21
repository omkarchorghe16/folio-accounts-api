package com.foliopro.accounts.common.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {
    private static String problem(String password) {
        return PasswordPolicy.problemWith(password, "asha.rao@example.com", "Asha", "Rao").orElse(null);
    }

    @Test
    void anOrdinaryPasswordPasses() {
        assertThat(problem("Sunrise2026")).isNull();
        assertThat(problem("correct-horse-7")).isNull();
    }

    @Test
    void aCommonPasswordIsRefusedAlsoWithDigitsAndSymbolsAddedAndWhateverTheCase() {
        assertThat(problem("password1")).contains("too common");
        assertThat(problem("Password123")).contains("too common");
        assertThat(problem("QWERTY2026!")).contains("too common");
        assertThat(problem("iloveyou99")).contains("too common");
    }

    @Test
    void aWordInsideALongerPasswordIsNotACommonPassword() {
        assertThat(problem("Mypassword-is-long-7")).isNull();
    }

    @Test
    void theNameOrTheEmailBeforeTheAtSignMustNotBeInIt() {
        assertThat(problem("MyAsha2026")).contains("name or email");
        assertThat(problem("xx-asha.rao-7")).contains("name or email");
        // A short name (under four letters) is not a useful test, so Rao alone does not refuse a password.
        assertThat(problem("Raoul2026x")).isNull();
    }

    @Test
    void tooManyBytesAreRefusedBecauseBcryptReadsOnly72() {
        assertThat(problem("a1".repeat(37))).contains("72 bytes");
        assertThat(problem("é1".repeat(25))).contains("72 bytes");
    }

    @Test
    void anUnknownEmailOrNameJustSkipsThoseChecks() {
        assertThat(PasswordPolicy.problemWith("Sunrise2026", null, null, null)).isEmpty();
        assertThat(PasswordPolicy.problemWith("Sunrise2026", "no-at-sign", " ", "x")).isEmpty();
    }
}
