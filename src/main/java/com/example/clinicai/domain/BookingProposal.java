package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Created by the AI tool; only the patient (via REST) can turn it into an appointment. */
@Entity
@Getter @Setter @NoArgsConstructor
public class BookingProposal {
    public enum Status { PENDING, CONFIRMED, DECLINED, SUPERSEDED }

    @Id private String token;
    @Column(nullable = false) private Long slotId;
    @Column(nullable = false) private String patientId;
    private String patientName;
    private String contact;
    @Column(nullable = false) private Instant expiresAt;
    private Instant createdAt = Instant.now();
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private Status status = Status.PENDING;
}
