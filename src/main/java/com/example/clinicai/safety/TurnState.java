package com.example.clinicai.safety;

import com.example.clinicai.domain.Urgency;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Per-request scratchpad shared with tools through ToolContext so code can verify what the model did. */
public final class TurnState {
    public static final String KEY = "turn";

    private final Set<String> retrievedTags = ConcurrentHashMap.newKeySet();
    private volatile Urgency urgency;

    public Set<String> retrievedTags() { return retrievedTags; }

    public Urgency urgency() { return urgency; }

    /** Keeps the most severe urgency recorded during the turn. */
    public synchronized void escalate(Urgency u) {
        if (urgency == null || u.ordinal() < urgency.ordinal()) urgency = u;
    }
}
