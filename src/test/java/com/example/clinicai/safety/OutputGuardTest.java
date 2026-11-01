package com.example.clinicai.safety;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class OutputGuardTest {
    private final OutputGuard g = new OutputGuard();

    @Test void passesVerifiedCitations() {
        var r = g.check("Guidelines recommend lifestyle changes first [S3].", Set.of("S3"));
        assertFalse(r.blocked());
    }

    @Test void blocksCitationNotRetrievedThisTurn() {
        var r = g.check("This is proven [S99].", Set.of("S3"));
        assertTrue(r.blocked());
        assertEquals(OutputGuard.FALLBACK, r.text());
    }

    @Test void blocksMedicationInstructions() {
        assertTrue(g.check("You should stop taking your medication.", Set.of()).blocked());
    }

    @Test void blocksDiscouragingCare() {
        assertTrue(g.check("There is nothing to worry about.", Set.of()).blocked());
    }
}
