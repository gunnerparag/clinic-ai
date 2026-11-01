package com.example.clinicai.chat;

import com.example.clinicai.appointments.AppointmentService;
import com.example.clinicai.appointments.Dtos.ChatReply;
import com.example.clinicai.config.AppProperties;
import com.example.clinicai.domain.Urgency;
import com.example.clinicai.safety.*;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Orchestrates: rate limit -> emergency rules -> input guard -> agent (tools) -> output guard. */
@Service
public class ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    public static final String DISCLAIMER =
        "General information from the clinic's approved medical literature, not medical advice. "
      + "It cannot diagnose or replace a clinician. In an emergency, call your local emergency number.";
    private static final String ERROR_REPLY =
        "Sorry, something went wrong on my side. Please try again, or contact the clinic directly if it is urgent.";

    private final ChatClient chatClient;
    private final AppointmentService appointments;
    private final EmergencyDetector emergency;
    private final InputGuard inputGuard;
    private final OutputGuard outputGuard;
    private final RateLimiter rateLimiter;
    private final AuditService audit;
    private final Clock clock;
    private final ZoneId zone;

    public ChatService(ChatClient chatClient, AppointmentService appointments, EmergencyDetector emergency,
                       InputGuard inputGuard, OutputGuard outputGuard, RateLimiter rateLimiter,
                       AuditService audit, Clock clock, AppProperties props) {
        this.chatClient = chatClient;
        this.appointments = appointments;
        this.emergency = emergency;
        this.inputGuard = inputGuard;
        this.outputGuard = outputGuard;
        this.rateLimiter = rateLimiter;
        this.audit = audit;
        this.clock = clock;
        this.zone = ZoneId.of(props.clinic().timezone());
    }

    public ChatReply handle(String userId, String sessionId, String message) {
        if (!rateLimiter.tryAcquire(userId))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, please slow down.");

        // 1. Emergency rules run first and never reach the LLM.
        Optional<EmergencyDetector.Hit> hit = emergency.detect(message);
        if (hit.isPresent()) {
            audit.log(userId, "EMERGENCY_TRIGGERED", "category=" + hit.get().category() + " rule=" + hit.get().rule());
            return reply(userId, emergency.messageFor(hit.get().category()), true);
        }

        // 2. Cheap injection filter.
        Optional<String> blocked = inputGuard.check(message);
        if (blocked.isPresent()) {
            audit.log(userId, "INPUT_BLOCKED", "rule=injection");
            return reply(userId, blocked.get(), false);
        }

        // 3. Agent turn. Identity and per-turn state are passed via ToolContext, not the prompt.
        TurnState turn = new TurnState();
        String text;
        try {
            text = chatClient.prompt()
                    .system(s -> s.param("today", today()))
                    .user(message)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId(userId, sessionId)))
                    .toolContext(Map.of("userId", userId, TurnState.KEY, turn))
                    .call()
                    .content();
        } catch (Exception e) {
            log.error("LLM call failed: {}", e.getClass().getSimpleName());   // never log message content
            audit.log(userId, "LLM_ERROR", e.getClass().getSimpleName());
            return reply(userId, ERROR_REPLY, false);
        }

        // 4. Code-enforced escalation if the model assessed an emergency.
        if (turn.urgency() == Urgency.EMERGENCY) {
            audit.log(userId, "EMERGENCY_TRIAGE", "source=model");
            return reply(userId, emergency.messageFor(EmergencyDetector.Category.MEDICAL_EMERGENCY), true);
        }

        // 5. Output checks.
        OutputGuard.Result checked = outputGuard.check(text, turn.retrievedTags());
        audit.log(userId, "TURN", "urgency=" + turn.urgency() + " sources=" + turn.retrievedTags()
                + " blocked=" + checked.blocked() + " issues=" + checked.issues());
        return reply(userId, checked.text(), false);
    }

    private ChatReply reply(String userId, String text, boolean isEmergency) {
        return new ChatReply(text, isEmergency, appointments.pendingProposals(userId), DISCLAIMER);
    }

    /** Hash of user+session: isolates users and fits the 36-char conversation_id column. */
    static String conversationId(String userId, String sessionId) {
        return UUID.nameUUIDFromBytes((userId + ":" + sessionId).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private String today() {
        return ZonedDateTime.now(clock.withZone(zone)).format(DateTimeFormatter.ofPattern("EEEE yyyy-MM-dd")) + " (" + zone + ")";
    }
}
