package com.example.clinicai.knowledge;

import java.nio.file.Path;
import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

@Component
public class PdfExtractor {

    /** Returns page-delimited text: "<<<PAGE n>>>" lines let the splitter keep page numbers for citations. */
    public String extract(Path pdf) {
        var config = PdfDocumentReaderConfig.builder().withPagesPerDocument(1).build();
        List<Document> pages = new PagePdfDocumentReader(new FileSystemResource(pdf), config).get();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) {
            String t = pages.get(i).getText();
            if (t == null || t.isBlank()) continue;
            sb.append("<<<PAGE ").append(i + 1).append(">>>\n").append(t.strip()).append('\n');
        }
        if (sb.length() < 200)
            throw new IllegalStateException("no extractable text (scanned PDF? run OCR first)");
        return sb.toString();
    }
}
