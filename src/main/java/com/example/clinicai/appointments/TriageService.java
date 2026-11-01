package com.example.clinicai.appointments;

import com.example.clinicai.domain.TriageRecord;
import com.example.clinicai.domain.Urgency;
import com.example.clinicai.repo.TriageRecordRepository;
import org.springframework.stereotype.Service;

@Service
public class TriageService {
    private final TriageRecordRepository repo;

    public TriageService(TriageRecordRepository repo) { this.repo = repo; }

    public Urgency record(String userId, String urgency, String specialty, String summary) {
        Urgency u;
        try {
            u = Urgency.valueOf(urgency == null ? "" : urgency.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BookingException("INVALID_INPUT", "urgency must be EMERGENCY, URGENT_TODAY, BOOK_APPOINTMENT or SELF_CARE_INFO");
        }
        TriageRecord r = new TriageRecord();
        r.setPatientId(userId);
        r.setUrgency(u);
        r.setSpecialty(specialty == null ? null : specialty.trim());
        String s = summary == null ? "" : summary.trim();
        r.setSummary(s.length() > 1500 ? s.substring(0, 1500) : s);
        repo.save(r);
        return u;
    }
}
