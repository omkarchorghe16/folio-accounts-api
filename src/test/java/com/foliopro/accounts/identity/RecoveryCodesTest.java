package com.foliopro.accounts.identity;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RecoveryCodesTest {
    @Test
    void aCodeHasFourGroupsOfFourWithoutLookAlikeCharacters() {
        Set<String> seen = new HashSet<>();
        for (int count = 0; count < 200; count++) {
            String code = RecoveryCodes.newCode();
            assertThat(code).matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){3}");
            seen.add(code);
        }
        assertThat(seen).hasSize(200);
    }

    @Test
    void aTypedCodeMatchesWhateverTheCaseSpacesAndHyphens() {
        String code = RecoveryCodes.newCode();
        String hash = RecoveryCodes.hash(code);

        assertThat(RecoveryCodes.matches(code.toLowerCase(), hash)).isTrue();
        assertThat(RecoveryCodes.matches(code.replace("-", " "), hash)).isTrue();
        assertThat(RecoveryCodes.matches(" " + code.replace("-", "") + " ", hash)).isTrue();
        assertThat(RecoveryCodes.matches(RecoveryCodes.newCode(), hash)).isFalse();
    }

    @Test
    void noStoredHashNeverMatchesAndTheHashIsNotTheCode() {
        String code = RecoveryCodes.newCode();

        assertThat(RecoveryCodes.matches(code, null)).isFalse();
        assertThat(RecoveryCodes.hash(code)).hasSize(64).doesNotContain(code.replace("-", ""));
    }
}
