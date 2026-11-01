package com.example.clinicai.knowledge;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.ai.vectorstore.VectorStore;

/** Adds a GIN full-text index to Spring AI's vector_store table (created when the VectorStore bean starts). */
@Component
public class FullTextIndexInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    // VectorStore is injected only to guarantee the table exists before this runs.
    public FullTextIndexInitializer(JdbcTemplate jdbc, VectorStore vectorStore) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("CREATE INDEX IF NOT EXISTS idx_vector_store_fts "
                   + "ON vector_store USING GIN (to_tsvector('english', content))");
    }
}
