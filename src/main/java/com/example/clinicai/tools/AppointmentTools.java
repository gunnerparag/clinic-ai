package com.example.clinicai.tools;

import com.example.clinicai.appointments.AppointmentService;
import com.example.clinicai.appointments.BookingException;
import com.example.clinicai.appointments.Dtos.ToolResult;
import com.example.clinicai.appointments.TriageService;
import com.example.clinicai.domain.Urgency;
import com.example.clinicai.safety.TurnState;
import java.util.function.Supplier;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Thin wrappers. The patient identity comes from ToolContext (set by the server from the
 * authenticated session), never from model-supplied arguments.
 */
@Component
public class AppointmentTools {

    private final AppointmentService service;
    private final TriageService triage;

    public AppointmentTools(AppointmentService service, TriageService triage) {
        this.service = service;
        this.triage = triage;
    }

    @Tool(description = "List free appointment slots on a date, optionally for one specialty. "
            + "Always call this before suggesting times. Never invent slots.")
    public ToolResult getAvailableSlots(
            @ToolParam(description = "Date in ISO format yyyy-MM-dd") String date,
            @ToolParam(description = "Specialty such as General Medicine, Cardiology or Dermatology. Leave empty for any.", required = false) String specialty) {
        return run(() -> {
            var slots = service.findFreeSlots(date, specialty);
            return slots.isEmpty()
                    ? ToolResult.ok("NO_SLOTS", "No free slots on that date. Offer another date.", slots)
                    : ToolResult.ok("OK", "Free slots (local clinic time).", slots);
        });
    }

    @Tool(description = "Create a booking PROPOSAL for a slot. This does not book anything: the patient must press "
            + "Confirm in the app. Only call after the patient chose a slot and gave their full name and phone or email.")
    public ToolResult proposeBooking(
            @ToolParam(description = "Slot id returned by getAvailableSlots") Long slotId,
            @ToolParam(description = "Patient's full name") String patientName,
            @ToolParam(description = "Patient's phone number or email") String contact,
            ToolContext ctx) {
        return run(() -> {
            var proposal = service.createProposal(slotId, patientName, contact, userId(ctx));
            return ToolResult.ok("AWAITING_PATIENT_CONFIRMATION",
                    "Proposal created. Tell the patient to press Confirm in the app before it expires. "
                  + "The appointment is NOT booked yet.", proposal);
        });
    }

    @Tool(description = "List the current patient's upcoming appointments.")
    public ToolResult getMyAppointments(ToolContext ctx) {
        return run(() -> ToolResult.ok("OK", "Upcoming appointments.", service.myAppointments(userId(ctx))));
    }

    @Tool(description = "Cancel one of the current patient's appointments by id. Confirm with the patient first.")
    public ToolResult cancelAppointment(
            @ToolParam(description = "Appointment id from getMyAppointments") Long appointmentId,
            ToolContext ctx) {
        return run(() -> ToolResult.ok("CANCELLED", "Appointment cancelled.", service.cancel(appointmentId, userId(ctx))));
    }

    @Tool(description = "Record your triage assessment whenever the patient describes symptoms. "
            + "urgency is one of EMERGENCY, URGENT_TODAY, BOOK_APPOINTMENT, SELF_CARE_INFO. "
            + "summary is a short neutral description of what the patient reported (no diagnosis).")
    public ToolResult recordTriage(
            @ToolParam(description = "EMERGENCY, URGENT_TODAY, BOOK_APPOINTMENT or SELF_CARE_INFO") String urgency,
            @ToolParam(description = "Suggested specialty, e.g. General Medicine", required = false) String specialty,
            @ToolParam(description = "Short neutral summary of reported symptoms") String summary,
            ToolContext ctx) {
        return run(() -> {
            Urgency u = triage.record(userId(ctx), urgency, specialty, summary);
            turn(ctx).escalate(u);
            String next = switch (u) {
                case EMERGENCY -> "The app will show emergency instructions. Do not continue booking.";
                case URGENT_TODAY -> "Advise same-day care and offer the earliest slots today; mention urgent care if it worsens.";
                case BOOK_APPOINTMENT -> "Offer to book an appointment with the suggested specialty.";
                case SELF_CARE_INFO -> "Share cited information and offer an appointment if symptoms persist.";
            };
            return ToolResult.ok("RECORDED", next, null);
        });
    }

    private static ToolResult run(Supplier<ToolResult> action) {
        try {
            return action.get();
        } catch (BookingException e) {
            return ToolResult.error(e.getCode(), e.getMessage());
        }
    }

    static String userId(ToolContext ctx) {
        Object v = ctx.getContext().get("userId");
        if (v == null) throw new IllegalStateException("No authenticated user in tool context");
        return v.toString();
    }

    static TurnState turn(ToolContext ctx) {
        return (TurnState) ctx.getContext().get(TurnState.KEY);
    }
}
