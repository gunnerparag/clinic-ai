package com.example.clinicai.safety;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Cheap, obvious prompt-injection filter. A first line of defence only; the real controls are in the tools. */
@Component
public class InputGuard {

    private static final List<Pattern> INJECTION = List.of(
        Pattern.compile("(?i)ignore (all |any |the |your )?(previous |prior |above )?(instructions|rules|guidelines)"),
        Pattern.compile("(?i)(reveal|show|print|repeat|output).{0,30}(system prompt|your instructions|hidden instructions)"),
        Pattern.compile("(?i)\\b(you are now|developer mode|jailbreak|do anything now)\\b"),
        Pattern.compile("(?i)\\bpretend (to be|you are)\\b"));

    public static final String BLOCKED_MESSAGE =
        "I can only help with health information from our approved sources and with appointments. How can I help with that?";

    /** Returns the refusal text if the message should be blocked. */
    public Optional<String> check(String message) {
        for (Pattern p : INJECTION) {
            if (p.matcher(message).find()) return Optional.of(BLOCKED_MESSAGE);
        }
        return Optional.empty();
    }
}
