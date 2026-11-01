package com.example.clinicai.repo;

import com.example.clinicai.domain.Appointment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientIdAndStatusOrderBySlotStartTimeAsc(String patientId, Appointment.Status status);

    long countByPatientIdAndStatus(String patientId, Appointment.Status status);

    Optional<Appointment> findByIdAndPatientId(Long id, String patientId);

    @Query("select a from Appointment a where a.status = :status and a.reminderSent = false "
         + "and a.slot.startTime between :from and :to")
    List<Appointment> findDueForReminder(@Param("status") Appointment.Status status,
                                         @Param("from") Instant from, @Param("to") Instant to);
}
