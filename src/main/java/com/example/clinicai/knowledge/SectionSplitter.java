package com.example.clinicai.knowledge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

/** Splits paper text by section and page, drops references/acknowledgements, then token-chunks. */
@Component
public class SectionSplitter {

    private static final Pattern PAGE = Pattern.compile("^<<<PAGE (\\d+)>>>$");
    private static final Pattern HEADING = Pattern.compile(
        "^(?:\\d+\\.?\\s*)?(abstract|introduction|background|methods?|materials and methods|results|discussion|"
      + "conclusions?|recommendations|summary|references|bibliography|acknowledge?ments?)\\s*:?$",
        Pattern.CASE_INSENSITIVE);

    private final TokenTextSplitter tokenSplitter = new TokenTextSplitter(400, 100, 5, 10000, true);

    public List<Document> split(String text, Map<String, Object> baseMetadata) {
        List<Document> sections = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        String section = "Body";
        Integer page = null;
        Integer bufPage = null;
        boolean skip = false;

        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            Matcher pm = PAGE.matcher(line);
            if (pm.matches()) {
                flush(sections, buf, section, bufPage, baseMetadata);
                page = Integer.parseInt(pm.group(1));
                continue;
            }
            Matcher hm = HEADING.matcher(line);
            if (hm.matches()) {
                flush(sections, buf, section, bufPage, baseMetadata);
                String h = hm.group(1).toLowerCase();
                skip = h.startsWith("reference") || h.startsWith("bibliograph") || h.startsWith("acknowledg");
                section = Character.toUpperCase(h.charAt(0)) + h.substring(1);
                continue;
            }
            if (skip || line.isEmpty()) continue;
            if (buf.isEmpty()) bufPage = page;
            buf.append(line).append('\n');
        }
        flush(sections, buf, section, bufPage, baseMetadata);
        return sections.isEmpty() ? List.of() : tokenSplitter.apply(sections);
    }

    private static void flush(List<Document> out, StringBuilder buf, String section, Integer page, Map<String, Object> base) {
        String t = buf.toString().strip();
        buf.setLength(0);
        if (t.length() < 40) return;
        Map<String, Object> meta = new HashMap<>(base);
        meta.put("section", section);
        if (page != null) meta.put("page", page);
        out.add(Document.builder().text(t).metadata(meta).build());
    }
}
