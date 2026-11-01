package com.example.clinicai.safety;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Code-level checks on the model's reply before it reaches the patient. */
@Component
public class OutputGuard {

    public record Result(String text, boolean blocked, List<String> issues) {}

    public static final String FALLBACK =
        "I can't answer that safely here. For advice about your own situation, please speak with a clinician. "
      + "I can help you book an appointment if you'd like.";

    private static final Pattern CITATION = Pattern.compile("\\[(S\\d+)]");

    private static final List<Pattern> UNSAFE = List.of(
        // instructions to start/stop/change medication or doses
        Pattern.compile("(?i)\\byou (should|can|could|may|might|need to|must|ought to) (start|stop|take|increase|decrease|double|skip|reduce|switch)\\b"),
        // diagnosis or reassurance that discourages care
        Pattern.compile("(?i)\\byou (probably|likely|definitely|certainly) have\\b|\\byou are suffering from\\b|\\bi (can )?diagnose\\b"),
        Pattern.compile("(?i)\\byou don'?t need (to )?(see|a) (a |the )?(doctor|clinician)\\b|\\bno need to (see|visit) (a |the )?(doctor|clinician)\\b|\\bnothing to worry about\\b"));

    public Result check(String reply, Set<String> retrievedTags) {
        if (reply == null || reply.isBlank()) return new Result(FALLBACK, true, List.of("EMPTY_REPLY"));
        List<String> issues = new ArrayList<>();
        Matcher m = CITATION.matcher(reply);
        while (m.find()) {
            if (!retrievedTags.contains(m.group(1))) issues.add("UNVERIFIED_CITATION:" + m.group(1));
        }
        for (Pattern p : UNSAFE) {
            if (p.matcher(reply).find()) issues.add("UNSAFE_PHRASE");
        }
        return issues.isEmpty() ? new Result(reply, false, issues) : new Result(FALLBACK, true, issues);
    }
}
