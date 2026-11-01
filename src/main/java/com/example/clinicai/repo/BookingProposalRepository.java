package com.example.clinicai.repo;

import com.example.clinicai.domain.BookingProposal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingProposalRepository extends JpaRepository<BookingProposal, String> {
    List<BookingProposal> findByPatientIdAndStatus(String patientId, BookingProposal.Status status);
    Optional<BookingProposal> findByTokenAndPatientId(String token, String patientId);
}
