package com.example.clinicai.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class KnowledgeSource {
    public enum Type { PDF, URL }
    public enum Status { EXTRACTING, PENDING_REVIEW, EMBEDDING, ACTIVE, REJECTED, RETIRED, FAILED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Type type;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status = Status.EXTRACTING;

    private String title;
    @Column(length = 1000) private String uri;         // stored file name (PDF) or URL
    @Column(unique = true) private String contentHash; // dedupe

    private String journal;
    private String doi;
    private Integer publicationYear;
    private String studyType;                           // guideline, meta-analysis, RCT, review ...
    private String specialty;

    @Column(columnDefinition = "text") private String extractedText;  // reviewed by a curator before embedding
    @Column(length = 1000) private String error;
    private String uploadedBy;
    private String reviewedBy;
    private Instant createdAt = Instant.now();
}
