package com.example.clinicai.knowledge;

import com.example.clinicai.config.AppProperties;
import com.example.clinicai.domain.KnowledgeSource;
import com.example.clinicai.repo.KnowledgeSourceRepository;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Slow steps (PDF parsing, embedding with local Ollama) run off the request thread, one at a time. */
@Component
public class IngestionWorker {
    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    private final KnowledgeSourceRepository repo;
    private final PdfExtractor pdf;
    private final UrlFetcher urls;
    private final SectionSplitter splitter;
    private final VectorStore vectorStore;
    private final Path uploadDir;

    public IngestionWorker(KnowledgeSourceRepository repo, PdfExtractor pdf, UrlFetcher urls,
                           SectionSplitter splitter, VectorStore vectorStore, AppProperties props) {
        this.repo = repo;
        this.pdf = pdf;
        this.urls = urls;
        this.splitter = splitter;
        this.vectorStore = vectorStore;
        this.uploadDir = Path.of(props.knowledge().uploadDir());
    }

    @Async("ingestionExecutor")
    public void extract(Long id) {
        KnowledgeSource s = repo.findById(id).orElseThrow();
        try {
            if (s.getType() == KnowledgeSource.Type.PDF) {
                s.setExtractedText(pdf.extract(uploadDir.resolve(s.getUri())));
            } else {
                UrlFetcher.Fetched f = urls.fetch(s.getUri());
                s.setExtractedText(f.text());
                if (s.getTitle() == null || s.getTitle().isBlank()) s.setTitle(f.title());
            }
            s.setStatus(KnowledgeSource.Status.PENDING_REVIEW);   // a curator must approve before embedding
        } catch (Exception e) {
            log.warn("Extraction failed for source {}: {}", id, e.getMessage());
            s.setStatus(KnowledgeSource.Status.FAILED);
            s.setError(truncate(e.getMessage()));
        }
        repo.save(s);
    }

    @Async("ingestionExecutor")
    public void embed(Long id) {
        KnowledgeSource s = repo.findById(id).orElseThrow();
        try {
            Map<String, Object> meta = new HashMap<>();
            meta.put("source_id", String.valueOf(id));
            meta.put("tag", "S" + id);                     // the citation tag the model must use
            put(meta, "title", s.getTitle());
            put(meta, "journal", s.getJournal());
            put(meta, "doi", s.getDoi());
            put(meta, "year", s.getPublicationYear());
            put(meta, "study_type", s.getStudyType());
            put(meta, "specialty", s.getSpecialty());

            List<Document> chunks = splitter.split(s.getExtractedText(), meta);
            if (chunks.isEmpty()) throw new IllegalStateException("no usable text after section splitting");
            vectorStore.add(chunks);
            s.setStatus(KnowledgeSource.Status.ACTIVE);
            s.setError(null);
        } catch (Exception e) {
            log.warn("Embedding failed for source {}: {}", id, e.getMessage());
            s.setStatus(KnowledgeSource.Status.FAILED);
            s.setError(truncate(e.getMessage()));
        }
        repo.save(s);
    }

    private static void put(Map<String, Object> m, String k, Object v) {
        if (v != null && !v.toString().isBlank()) m.put(k, v);   // Document metadata must not contain nulls
    }

    private static String truncate(String s) {
        if (s == null) return "unknown error";
        return s.length() > 900 ? s.substring(0, 900) : s;
    }
}
