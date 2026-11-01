package com.example.clinicai.knowledge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Hybrid retrieval: pgvector similarity + Postgres full-text, merged with Reciprocal Rank Fusion.
 * Full-text matters for exact medical terms (drug names, abbreviations) that embeddings handle poorly.
 * Only ACTIVE sources are in the vector store, so no status filtering is needed here.
 */
@Service
public class LiteratureSearchService {

    public record Hit(String tag, String text, Map<String, Object> meta) {}

    private static final int CANDIDATES = 15;
    private static final int RRF_K = 60;
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public LiteratureSearchService(VectorStore vectorStore, JdbcTemplate jdbc, ObjectMapper mapper) {
        this.vectorStore = vectorStore;
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public List<Hit> search(String query, int topK) {
        if (query == null || query.isBlank()) return List.of();

        List<Document> vec = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query).topK(CANDIDATES).similarityThreshold(0.5).build());
        List<Document> kw = keywordSearch(query);

        Map<String, Double> scores = new HashMap<>();
        Map<String, Document> docs = new LinkedHashMap<>();
        fuse(vec == null ? List.of() : vec, scores, docs);
        fuse(kw, scores, docs);

        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .map(e -> docs.get(e.getKey()))
                .filter(d -> d.getMetadata().get("tag") != null && d.getText() != null)
                .limit(topK)
                .map(d -> new Hit(d.getMetadata().get("tag").toString(), d.getText(), d.getMetadata()))
                .toList();
    }

    private static void fuse(List<Document> ranked, Map<String, Double> scores, Map<String, Document> docs) {
        for (int i = 0; i < ranked.size(); i++) {
            Document d = ranked.get(i);
            scores.merge(d.getId(), 1.0 / (RRF_K + i + 1), Double::sum);
            docs.putIfAbsent(d.getId(), d);
        }
    }

    private List<Document> keywordSearch(String query) {
        String sql = """
            SELECT id::text, content, metadata::text FROM vector_store
            WHERE to_tsvector('english', content) @@ websearch_to_tsquery('english', ?)
            ORDER BY ts_rank(to_tsvector('english', content), websearch_to_tsquery('english', ?)) DESC
            LIMIT ?
            """;
        try {
            return jdbc.query(sql, (rs, i) -> Document.builder()
                    .id(rs.getString(1))
                    .text(rs.getString(2))
                    .metadata(parse(rs.getString(3)))
                    .build(), query, query, CANDIDATES);
        } catch (Exception e) {
            return List.of();   // keyword search is best-effort; vector results still work
        }
    }

    private Map<String, Object> parse(String json) {
        try {
            return json == null ? Map.of() : mapper.readValue(json, MAP);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
