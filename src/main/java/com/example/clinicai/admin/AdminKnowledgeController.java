package com.example.clinicai.admin;

import com.example.clinicai.appointments.Dtos.KnowledgeSourceDto;
import com.example.clinicai.knowledge.IngestionService;
import com.example.clinicai.knowledge.IngestionService.SourceMeta;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Curator workflow: submit -> extract -> review text -> approve (embed) / reject / retire. */
@RestController
@RequestMapping("/api/admin/knowledge")
public class AdminKnowledgeController {

    public record UrlRequest(String url, String title, String journal, String doi, Integer year,
                             String studyType, String specialty) {}

    private final IngestionService ingestion;

    public AdminKnowledgeController(IngestionService ingestion) { this.ingestion = ingestion; }

    @PostMapping(path = "/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public KnowledgeSourceDto uploadPdf(@RequestPart("file") MultipartFile file,
                                        @RequestParam(required = false) String title,
                                        @RequestParam(required = false) String journal,
                                        @RequestParam(required = false) String doi,
                                        @RequestParam(required = false) Integer year,
                                        @RequestParam(required = false) String studyType,
                                        @RequestParam(required = false) String specialty,
                                        Authentication auth) throws IOException {
        var meta = new SourceMeta(title, journal, doi, year, studyType, specialty);
        return KnowledgeSourceDto.of(ingestion.submitPdf(file, meta, auth.getName()), false);
    }

    @PostMapping("/url")
    public KnowledgeSourceDto addUrl(@RequestBody UrlRequest r, Authentication auth) {
        var meta = new SourceMeta(r.title(), r.journal(), r.doi(), r.year(), r.studyType(), r.specialty());
        return KnowledgeSourceDto.of(ingestion.submitUrl(r.url(), meta, auth.getName()), false);
    }

    @GetMapping
    public List<KnowledgeSourceDto> list() {
        return ingestion.list().stream().map(s -> KnowledgeSourceDto.of(s, false)).toList();
    }

    /** Includes the extracted text so the curator can check what will be embedded (tables and OCR need a human eye). */
    @GetMapping("/{id}")
    public KnowledgeSourceDto get(@PathVariable Long id) {
        return KnowledgeSourceDto.of(ingestion.get(id), true);
    }

    @PostMapping("/{id}/approve")
    public KnowledgeSourceDto approve(@PathVariable Long id, Authentication auth) {
        return KnowledgeSourceDto.of(ingestion.approve(id, auth.getName()), false);
    }

    @PostMapping("/{id}/reject")
    public KnowledgeSourceDto reject(@PathVariable Long id, Authentication auth) {
        return KnowledgeSourceDto.of(ingestion.reject(id, auth.getName()), false);
    }

    @PostMapping("/{id}/retire")
    public KnowledgeSourceDto retire(@PathVariable Long id, Authentication auth) {
        return KnowledgeSourceDto.of(ingestion.retire(id, auth.getName()), false);
    }
}
