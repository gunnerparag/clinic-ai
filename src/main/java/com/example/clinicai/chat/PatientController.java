package com.example.clinicai.chat;

import com.example.clinicai.appointments.AppointmentService;
import com.example.clinicai.appointments.Dtos.AppointmentDto;
import com.example.clinicai.appointments.Dtos.ProposalDto;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Patient-facing REST: confirming a booking is a human action, deliberately outside the model's reach. */
@RestController
@RequestMapping("/api")
public class PatientController {

    private final AppointmentService service;

    public PatientController(AppointmentService service) { this.service = service; }

    @GetMapping("/proposals")
    public List<ProposalDto> pending(Authentication auth) {
        return service.pendingProposals(auth.getName());
    }

    /** shareTriage is the patient's explicit consent to attach their latest triage summary for the clinician. */
    @PostMapping("/proposals/{token}/confirm")
    public AppointmentDto confirm(@PathVariable String token,
                                  @RequestParam(defaultValue = "false") boolean shareTriage,
                                  Authentication auth) {
        return service.confirm(token, auth.getName(), shareTriage);
    }

    @DeleteMapping("/proposals/{token}")
    public void decline(@PathVariable String token, Authentication auth) {
        service.decline(token, auth.getName());
    }

    @GetMapping("/appointments")
    public List<AppointmentDto> mine(Authentication auth) {
        return service.myAppointments(auth.getName());
    }

    @DeleteMapping("/appointments/{id}")
    public AppointmentDto cancel(@PathVariable Long id, Authentication auth) {
        return service.cancel(id, auth.getName());
    }
}
