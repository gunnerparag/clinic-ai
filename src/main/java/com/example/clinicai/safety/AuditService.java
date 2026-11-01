package com.example.clinicai.safety;

import com.example.clinicai.domain.AuditLog;
import com.example.clinicai.repo.AuditLogRepository;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditLogRepository repo;

    public AuditService(AuditLogRepository repo) { this.repo = repo; }

    /** detail must be structured metadata (ids, categories, counts), never message text. */
    public void log(String userId, String eventType, String detail) {
        repo.save(new AuditLog(userId, eventType, detail));
    }
}
