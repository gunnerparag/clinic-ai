package com.example.clinicai.appointments;

import com.example.clinicai.domain.Appointment;
import com.example.clinicai.repo.AppointmentRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Stub: replace the log lines with an email/SMS provider.
 * Log appointment ids only; never log names, contacts, or health details.
 */
@Component
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final AppointmentRepository appointments;
    private final Clock clock;

    public NotificationService(AppointmentRepository appointments, Clock clock) {
        this.appointments = appointments;
        this.clock = clock;
    }

    @TransactionalEventListener
    public void onBooked(AppointmentEvents.Booked e) {
        log.info("TODO send booking confirmation for appointment {}", e.appointmentId());
    }

    @TransactionalEventListener
    public void onCancelled(AppointmentEvents.Cancelled e) {
        log.info("TODO send cancellation notice for appointment {}", e.appointmentId());
    }

    @Scheduled(fixedDelayString = "PT15M")
    @Transactional
    public void sendReminders() {
        Instant now = clock.instant();
        for (Appointment a : appointments.findDueForReminder(Appointment.Status.BOOKED,
                now.plus(Duration.ofHours(23)), now.plus(Duration.ofHours(25)))) {
            log.info("TODO send reminder for appointment {}", a.getId());
            a.setReminderSent(true);
        }
    }
}
