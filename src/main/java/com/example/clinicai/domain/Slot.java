package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "slot", uniqueConstraints =
    @UniqueConstraint(name = "uq_slot_provider_start", columnNames = {"provider_id", "start_time"}))
@Getter @Setter @NoArgsConstructor
public class Slot {
    public enum Status { AVAILABLE, BOOKED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "provider_id")
    private Provider provider;

    @Column(nullable = false) private Instant startTime;
    @Column(nullable = false) private Instant endTime;

    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private Status status = Status.AVAILABLE;

    @Version private Long version;

    public Slot(Provider provider, Instant startTime, Instant endTime) {
        this.provider = provider;
        this.startTime = startTime;
        this.endTime = endTime;
    }
}
