package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Structured events only. Never store raw patient message text here. */
@Entity
@Getter @Setter @NoArgsConstructor
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Instant ts = Instant.now();
    private String userId;
    private String eventType;
    @Column(length = 1000) private String detail;

    public AuditLog(String userId, String eventType, String detail) {
        this.userId = userId;
        this.eventType = eventType;
        this.detail = detail != null && detail.length() > 1000 ? detail.substring(0, 1000) : detail;
    }
}
