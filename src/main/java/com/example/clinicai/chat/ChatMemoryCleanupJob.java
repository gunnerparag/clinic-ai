package com.example.clinicai.chat;

import com.example.clinicai.config.AppProperties;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Retention: deletes chat memory rows older than the configured window.
 * (The JDBC repository rewrites a conversation's rows on each turn, so this is "since last activity".)
 * Table/column names come from Spring AI's bundled schema; check them if you upgrade Spring AI.
 */
@Component
public class ChatMemoryCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(ChatMemoryCleanupJob.class);

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final int retentionHours;

    public ChatMemoryCleanupJob(JdbcTemplate jdbc, Clock clock, AppProperties props) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.retentionHours = props.safety().chatRetentionHours();
    }

    @Scheduled(cron = "0 15 * * * *")
    public void purge() {
        Timestamp cutoff = Timestamp.from(clock.instant().minus(Duration.ofHours(retentionHours)));
        int n = jdbc.update("DELETE FROM spring_ai_chat_memory WHERE \"timestamp\" < ?", cutoff);
        if (n > 0) log.info("Purged {} expired chat memory rows", n);
    }
}
