package com.example.clinicai.appointments;

import com.example.clinicai.appointments.Dtos.*;
import com.example.clinicai.config.AppProperties;
import com.example.clinicai.domain.*;
import com.example.clinicai.repo.*;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** All booking rules live here, in code. The LLM can only call these through narrow tools. */
@Service
public class AppointmentService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9][0-9\\s-]{6,16}[0-9]$");

    private final SlotRepository slots;
    private final AppointmentRepository appointments;
    private final BookingProposalRepository proposals;
    private final TriageRecordRepository triage;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final AppProperties.Clinic cfg;
    private final ZoneId zone;

    public AppointmentService(SlotRepository slots, AppointmentRepository appointments,
                              BookingProposalRepository proposals, TriageRecordRepository triage,
                              ApplicationEventPublisher events, Clock clock, AppProperties props) {
        this.slots = slots;
        this.appointments = appointments;
        this.proposals = proposals;
        this.triage = triage;
        this.events = events;
        this.clock = clock;
        this.cfg = props.clinic();
        this.zone = ZoneId.of(cfg.timezone());
    }

    public ZoneId zone() { return zone; }

    // ---------- read ----------

    @Transactional(readOnly = true)
    public List<SlotDto> findFreeSlots(String isoDate, String specialty) {
        LocalDate date;
        try {
            date = LocalDate.parse(isoDate == null ? "" : isoDate.trim());
        } catch (DateTimeParseException e) {
            throw new BookingException("INVALID_INPUT", "date must be in yyyy-MM-dd format");
        }
        Instant now = clock.instant();
        Instant from = date.atStartOfDay(zone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();
        if (to.isBefore(now)) throw new BookingException("INVALID_INPUT", "that date is in the past");
        if (from.isAfter(now.plus(Duration.ofDays(cfg.bookingHorizonDays()))))
            throw new BookingException("INVALID_INPUT", "bookings open up to " + cfg.bookingHorizonDays() + " days ahead");
        if (from.isBefore(now)) from = now;
        String spec = specialty == null ? "" : specialty.trim();
        Instant lowerBound = from;
        return slots.findByStatusAndStartTimeBetweenOrderByStartTime(Slot.Status.AVAILABLE, lowerBound, to).stream()
                .filter(s -> spec.isEmpty() || s.getProvider().getSpecialty().equalsIgnoreCase(spec))
                .limit(12)
                .map(s -> SlotDto.of(s, zone))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> myAppointments(String userId) {
        return appointments.findByPatientIdAndStatusOrderBySlotStartTimeAsc(userId, Appointment.Status.BOOKED).stream()
                .filter(a -> a.getSlot().getStartTime().isAfter(clock.instant()))
                .map(a -> AppointmentDto.of(a, zone)).toList();
    }

    @Transactional(readOnly = true)
    public List<ProposalDto> pendingProposals(String userId) {
        Instant now = clock.instant();
        return proposals.findByPatientIdAndStatus(userId, BookingProposal.Status.PENDING).stream()
                .filter(p -> p.getExpiresAt().isAfter(now))
                .map(p -> toDto(p, slots.findById(p.getSlotId()).orElse(null))).toList();
    }

    // ---------- write ----------

    /** Step 1 (called by the AI tool): creates a proposal. Does NOT book. */
    @Transactional
    public ProposalDto createProposal(Long slotId, String name, String contact, String userId) {
        if (slotId == null) throw new BookingException("INVALID_INPUT", "slotId is required");
        String n = name == null ? "" : name.trim();
        String c = contact == null ? "" : contact.trim();
        if (n.length() < 2 || n.length() > 100) throw new BookingException("INVALID_INPUT", "please provide the patient's full name");
        if (!EMAIL.matcher(c).matches() && !PHONE.matcher(c).matches())
            throw new BookingException("INVALID_INPUT", "please provide a valid phone number or email");

        Slot slot = slots.findById(slotId).orElseThrow(() -> new BookingException("SLOT_NOT_FOUND", "no such slot"));
        if (slot.getStatus() != Slot.Status.AVAILABLE) throw new BookingException("SLOT_TAKEN", "that slot is no longer available");
        Instant now = clock.instant();
        if (!slot.getStartTime().isAfter(now.plus(Duration.ofMinutes(30))))
            throw new BookingException("TOO_LATE", "that slot is too soon to book online; please call the clinic");
        if (slot.getStartTime().isAfter(now.plus(Duration.ofDays(cfg.bookingHorizonDays()))))
            throw new BookingException("INVALID_INPUT", "slot is beyond the booking horizon");
        if (appointments.countByPatientIdAndStatus(userId, Appointment.Status.BOOKED) >= cfg.maxActiveBookings())
            throw new BookingException("LIMIT_REACHED", "you already have the maximum number of active appointments");

        proposals.findByPatientIdAndStatus(userId, BookingProposal.Status.PENDING)
                .forEach(p -> p.setStatus(BookingProposal.Status.SUPERSEDED));

        BookingProposal p = new BookingProposal();
        p.setToken(UUID.randomUUID().toString());
        p.setSlotId(slotId);
        p.setPatientId(userId);
        p.setPatientName(n);
        p.setContact(c);
        p.setExpiresAt(now.plus(Duration.ofMinutes(cfg.proposalTtlMinutes())));
        proposals.save(p);
        return toDto(p, slot);
    }

    /** Step 2 (called by the patient via REST, never by the model): books the slot. */
    @Transactional
    public AppointmentDto confirm(String token, String userId, boolean shareTriage) {
        BookingProposal p = proposals.findByTokenAndPatientId(token, userId)
                .orElseThrow(() -> new BookingException("NOT_FOUND", "proposal not found"));
        Instant now = clock.instant();
        if (p.getStatus() != BookingProposal.Status.PENDING)
            throw new BookingException("INVALID_INPUT", "this proposal is no longer valid");
        if (!p.getExpiresAt().isAfter(now))
            throw new BookingException("PROPOSAL_EXPIRED", "the proposal expired; please ask for the slot again");

        Slot slot = slots.findByIdForUpdate(p.getSlotId())
                .orElseThrow(() -> new BookingException("SLOT_NOT_FOUND", "no such slot"));
        if (slot.getStatus() != Slot.Status.AVAILABLE) throw new BookingException("SLOT_TAKEN", "that slot was just taken");
        if (appointments.countByPatientIdAndStatus(userId, Appointment.Status.BOOKED) >= cfg.maxActiveBookings())
            throw new BookingException("LIMIT_REACHED", "maximum active appointments reached");

        slot.setStatus(Slot.Status.BOOKED);
        Appointment a = new Appointment();
        a.setSlot(slot);
        a.setPatientId(userId);
        a.setPatientName(p.getPatientName());
        a.setContact(p.getContact());
        if (shareTriage) {
            triage.findFirstByPatientIdOrderByCreatedAtDesc(userId)
                  .filter(t -> t.getCreatedAt().isAfter(now.minus(Duration.ofHours(24))))
                  .ifPresent(t -> a.setTriageSummary(t.getUrgency() + " / " + t.getSpecialty() + ": " + t.getSummary()));
        }
        appointments.save(a);
        p.setStatus(BookingProposal.Status.CONFIRMED);
        events.publishEvent(new AppointmentEvents.Booked(a.getId()));
        return AppointmentDto.of(a, zone);
    }

    @Transactional
    public void decline(String token, String userId) {
        BookingProposal p = proposals.findByTokenAndPatientId(token, userId)
                .orElseThrow(() -> new BookingException("NOT_FOUND", "proposal not found"));
        if (p.getStatus() == BookingProposal.Status.PENDING) p.setStatus(BookingProposal.Status.DECLINED);
    }

    @Transactional
    public AppointmentDto cancel(Long appointmentId, String userId) {
        // Ownership is part of the query: another patient's id simply "does not exist".
        Appointment a = appointments.findByIdAndPatientId(appointmentId, userId)
                .orElseThrow(() -> new BookingException("NOT_FOUND", "appointment not found"));
        if (a.getStatus() != Appointment.Status.BOOKED)
            throw new BookingException("INVALID_INPUT", "appointment is already cancelled");
        if (a.getSlot().getStartTime().isBefore(clock.instant().plus(Duration.ofHours(cfg.cancellationWindowHours()))))
            throw new BookingException("TOO_LATE", "it is within the cancellation window; please call the clinic");
        Slot slot = slots.findByIdForUpdate(a.getSlot().getId())
                .orElseThrow(() -> new BookingException("SLOT_NOT_FOUND", "no such slot"));
        slot.setStatus(Slot.Status.AVAILABLE);
        a.setStatus(Appointment.Status.CANCELLED);
        events.publishEvent(new AppointmentEvents.Cancelled(a.getId()));
        return AppointmentDto.of(a, zone);
    }

    private ProposalDto toDto(BookingProposal p, Slot s) {
        return new ProposalDto(p.getToken(), p.getSlotId(),
                s == null ? null : s.getProvider().getName(),
                s == null ? null : Dtos.fmt(s.getStartTime(), zone),
                p.getPatientName(), p.getExpiresAt());
    }
}
