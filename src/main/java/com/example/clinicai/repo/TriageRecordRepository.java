package com.example.clinicai.repo;

import com.example.clinicai.domain.TriageRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TriageRecordRepository extends JpaRepository<TriageRecord, Long> {
    Optional<TriageRecord> findFirstByPatientIdOrderByCreatedAtDesc(String patientId);
}
