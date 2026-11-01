package com.example.clinicai.appointments;

import com.example.clinicai.domain.Appointment;
import com.example.clinicai.domain.KnowledgeSource;
import com.example.clinicai.domain.Slot;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static String fmt(Instant t, ZoneId zone) {
        return FMT.format(t.atZone(zone));
    }

    public record SlotDto(Long slotId, String provider, String specialty, String start, String end) {
        public static SlotDto of(Slot s, ZoneId z) {
            return new SlotDto(s.getId(), s.getProvider().getName(), s.getProvider().getSpecialty(),
                    fmt(s.getStartTime(), z), fmt(s.getEndTime(), z));
        }
    }

    public record ProposalDto(String token, Long slotId, String provider, String start,
                              String patientName, Instant expiresAt) {}

    public record AppointmentDto(Long id, String provider, String specialty, String start, String status) {
        public static AppointmentDto of(Appointment a, ZoneId z) {
            return new AppointmentDto(a.getId(), a.getSlot().getProvider().getName(),
                    a.getSlot().getProvider().getSpecialty(), fmt(a.getSlot().getStartTime(), z),
                    a.getStatus().name());
        }
    }

    /** Uniform shape for every tool result so the model can recover from errors. */
    public record ToolResult(String status, String message, Object data) {
        public static ToolResult ok(String status, String message, Object data) {
            return new ToolResult(status, message, data);
        }
        public static ToolResult error(String code, String message) {
            return new ToolResult(code, message, null);
        }
    }

    public record ChatReply(String reply, boolean emergency, List<ProposalDto> pendingProposals, String disclaimer) {}

    public record KnowledgeSourceDto(Long id, String type, String title, String status, String journal, String doi,
                                     Integer year, String studyType, String specialty, String error,
                                     Instant createdAt, String textPreview) {
        public static KnowledgeSourceDto of(KnowledgeSource s, boolean withPreview) {
            String preview = null;
            if (withPreview && s.getExtractedText() != null) {
                String t = s.getExtractedText();
                preview = t.length() > 20000 ? t.substring(0, 20000) + "\n[truncated]" : t;
            }
            return new KnowledgeSourceDto(s.getId(), s.getType().name(), s.getTitle(), s.getStatus().name(),
                    s.getJournal(), s.getDoi(), s.getPublicationYear(), s.getStudyType(), s.getSpecialty(),
                    s.getError(), s.getCreatedAt(), preview);
        }
    }
}
