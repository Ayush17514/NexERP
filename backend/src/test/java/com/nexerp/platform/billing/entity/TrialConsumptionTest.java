package com.nexerp.platform.billing.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class TrialConsumptionTest {

    @Test
    void hashCanonicalEmail_normalizesCaseWhitespacePlusTagAndGmailDots() {
        String base = TrialConsumption.hashCanonicalEmail("user@gmail.com");
        assertEquals(base, TrialConsumption.hashCanonicalEmail("  USER@gmail.com  "));
        assertEquals(base, TrialConsumption.hashCanonicalEmail("u.s.e.r+trial1@gmail.com"));
        assertEquals(base, TrialConsumption.hashCanonicalEmail("user+alias@googlemail.com"));
        assertEquals(64, base.length());
        assertNotEquals(base, TrialConsumption.hashCanonicalEmail("other@gmail.com"));
    }

    @Test
    void hashCanonicalEmail_stripsPlusTagOnCustomDomainButKeepsDots() {
        String base = TrialConsumption.hashCanonicalEmail("first.last@acme.com");
        assertEquals(base, TrialConsumption.hashCanonicalEmail("first.last+signup2@acme.com"));
        assertNotEquals(base, TrialConsumption.hashCanonicalEmail("firstlast@acme.com"));
    }
}
