package com.example.clinicai.knowledge;

import com.example.clinicai.config.AppProperties;
import com.example.clinicai.domain.KnowledgeSource;
import com.example.clinicai.domain.KnowledgeSource.Status;
import com.example.clinicai.repo.KnowledgeSourceRepository;
import com.example.clinicai.safety.AuditService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class IngestionService {

    public record SourceMeta(String title, String journal, String doi, Integer year, String studyType, String specialty) {}

    private final KnowledgeSourceRepository repo;
    private final IngestionWorker worker;
    private final UrlFetcher urls;
    private final VectorStore vectorStore;
    private final AuditService audit;
    private final Path uploadDir;

    public IngestionService(KnowledgeSourceRepository repo, IngestionWorker worker, UrlFetcher urls,
                            VectorStore vectorStore, AuditService audit, AppProperties props) {
        this.repo = repo;
        this.worker = worker;
        this.urls = urls;
        this.vectorStore = vectorStore;
        this.audit = audit;
        this.uploadDir = Path.of(props.knowledge().uploadDir());
    }

    public KnowledgeSource submitPdf(MultipartFile file, SourceMeta meta, String adminId) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("file is empty");
        byte[] bytes = file.getBytes();
        if (bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.ISO_8859_1).equals("%PDF-"))
            throw new IllegalArgumentException("not a PDF file");
        String hash = sha256(bytes);
        ensureNew(hash);

        Files.createDirectories(uploadDir);
        String stored = UUID.randomUUID() + ".pdf";           // never use the client's file name on disk
        Files.write(uploadDir.resolve(stored), bytes);

        KnowledgeSource s = base(KnowledgeSource.Type.PDF, meta, adminId);
        s.setUri(stored);
        s.setContentHash(hash);
        if (isBlank(s.getTitle())) s.setTitle(cleanName(file.getOriginalFilename()));
        s = repo.save(s);
        audit.log(adminId, "KNOWLEDGE_SUBMITTED", "id=" + s.getId() + " type=PDF");
        worker.extract(s.getId());
        return s;
    }

    public KnowledgeSource submitUrl(String url, SourceMeta meta, String adminId) {
        urls.validate(url);                                    // fail fast on bad/non-allowlisted hosts
        String hash = sha256(url.trim().getBytes(StandardCharsets.UTF_8));
        ensureNew(hash);
        KnowledgeSource s = base(KnowledgeSource.Type.URL, meta, adminId);
        s.setUri(url.trim());
        s.setContentHash(hash);
        s = repo.save(s);
        audit.log(adminId, "KNOWLEDGE_SUBMITTED", "id=" + s.getId() + " type=URL");
        worker.extract(s.getId());
        return s;
    }

    public KnowledgeSource approve(Long id, String adminId) {
        KnowledgeSource s = get(id);
        if (s.getStatus() != Status.PENDING_REVIEW) throw new IllegalStateException("only PENDING_REVIEW sources can be approved");
        s.setStatus(Status.EMBEDDING);
        s.setReviewedBy(adminId);
        s = repo.save(s);
        audit.log(adminId, "KNOWLEDGE_APPROVED", "id=" + id);
        worker.embed(id);
        return s;
    }

    public KnowledgeSource reject(Long id, String adminId) {
        KnowledgeSource s = get(id);
        if (s.getStatus() != Status.PENDING_REVIEW && s.getStatus() != Status.FAILED)
            throw new IllegalStateException("only PENDING_REVIEW or FAILED sources can be rejected");
        s.setStatus(Status.REJECTED);
        s.setReviewedBy(adminId);
        audit.log(adminId, "KNOWLEDGE_REJECTED", "id=" + id);
        return repo.save(s);
    }

    /** Removes a source's chunks from search (superseded guideline, retraction, ...). */
    public KnowledgeSource retire(Long id, String adminId) {
        KnowledgeSource s = get(id);
        if (s.getStatus() != Status.ACTIVE) throw new IllegalStateException("only ACTIVE sources can be retired");
        vectorStore.delete("source_id == '" + id + "'");
        s.setStatus(Status.RETIRED);
        s.setReviewedBy(adminId);
        audit.log(adminId, "KNOWLEDGE_RETIRED", "id=" + id);
        return repo.save(s);
    }

    public List<KnowledgeSource> list() { return repo.findAll(); }

    public KnowledgeSource get(Long id) {
        return repo.findById(id).orElseThrow(() -> new IllegalArgumentException("source not found"));
    }

    private KnowledgeSource base(KnowledgeSource.Type type, SourceMeta m, String adminId) {
        KnowledgeSource s = new KnowledgeSource();
        s.setType(type);
        s.setUploadedBy(adminId);
        if (m != null) {
            s.setTitle(m.title());
            s.setJournal(m.journal());
            s.setDoi(m.doi());
            s.setPublicationYear(m.year());
            s.setStudyType(m.studyType());
            s.setSpecialty(m.specialty());
        }
        return s;
    }

    private void ensureNew(String hash) {
        if (repo.findByContentHash(hash).isPresent()) throw new IllegalStateException("this source was already submitted");
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }

    private static String cleanName(String n) {
        if (n == null) return "Untitled PDF";
        String base = n.replace('\\', '/');
        return base.substring(base.lastIndexOf('/') + 1);
    }

    private static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
