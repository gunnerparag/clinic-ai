package com.example.clinicai.chat;

import com.example.clinicai.appointments.Dtos.ChatReply;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    public record ChatRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{1,64}") String sessionId,
        @NotBlank @Size(max = 1000) String message) {}

    private final ChatService chat;

    public ChatController(ChatService chat) { this.chat = chat; }

    @PostMapping
    public ChatReply chat(@Valid @RequestBody ChatRequest req, Authentication auth) {
        return chat.handle(auth.getName(), req.sessionId(), req.message());
    }
}
