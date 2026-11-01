package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class TriageRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false) private String patientId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Urgency urgency;
    private String specialty;
    @Column(length = 1500) private String summary;
    private Instant createdAt = Instant.now();
}
