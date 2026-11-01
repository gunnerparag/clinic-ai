package com.example.clinicai.appointments;

public final class AppointmentEvents {
    private AppointmentEvents() {}
    public record Booked(Long appointmentId) {}
    public record Cancelled(Long appointmentId) {}
}
