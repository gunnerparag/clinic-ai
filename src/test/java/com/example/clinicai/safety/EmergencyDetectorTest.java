package com.example.clinicai.safety;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EmergencyDetectorTest {
    private final EmergencyDetector d = new EmergencyDetector();

    @Test void flagsChestPain() {
        assertEquals(EmergencyDetector.Category.MEDICAL_EMERGENCY, d.detect("I have crushing chest pain").orElseThrow().category());
    }

    @Test void handlesCurlyApostrophe() {
        assertTrue(d.detect("I can\u2019t breathe properly").isPresent());
    }

    @Test void flagsSelfHarmAsMentalHealthCategory() {
        assertEquals(EmergencyDetector.Category.MENTAL_HEALTH_CRISIS, d.detect("I want to die").orElseThrow().category());
    }

    @Test void ignoresNormalBookingRequests() {
        assertTrue(d.detect("I'd like to book a routine checkup next Tuesday").isEmpty());
    }
}
