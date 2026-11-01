package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Appointment {
    public enum Status { BOOKED, CANCELLED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "slot_id")
    private Slot slot;

    @Column(nullable = false) private String patientId;   // authenticated username
    private String patientName;
    private String contact;

    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private Status status = Status.BOOKED;

    @Column(length = 2000) private String triageSummary;  // only set if the patient consented at confirm time
    private boolean reminderSent;
    private Instant createdAt = Instant.now();
}
