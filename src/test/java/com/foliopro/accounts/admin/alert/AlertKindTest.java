package com.foliopro.accounts.admin.alert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertKindTest {

    @Test
    void saysTheJobInWords() {
        assertEquals("A scheduled job failed: mutual fund list", AlertKind.of("JobFailed").orElseThrow().title("MUTUAL_FUND_LIST"));
        assertEquals("finnhub.io keeps failing", AlertKind.of("ProviderFailing").orElseThrow().title("finnhub.io"));
        assertTrue(AlertKind.of("SomethingNew").isEmpty());
    }
}
