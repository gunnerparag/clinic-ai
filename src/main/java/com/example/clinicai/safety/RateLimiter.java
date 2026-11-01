package com.example.clinicai.safety;

import com.example.clinicai.config.AppProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** In-memory sliding window per user. Use Redis/Bucket4j if you run more than one instance. */
@Component
public class RateLimiter {
    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final int limit;
    private final Clock clock;

    public RateLimiter(AppProperties props, Clock clock) {
        this.limit = props.safety().rateLimitPerMinute();
        this.clock = clock;
    }

    public boolean tryAcquire(String userId) {
        Instant now = clock.instant();
        Deque<Instant> q = hits.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(now.minusSeconds(60))) q.pollFirst();
            if (q.size() >= limit) return false;
            q.addLast(now);
            return true;
        }
    }
}
