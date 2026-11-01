package com.example.clinicai.tools;

import com.example.clinicai.knowledge.LiteratureSearchService;
import com.example.clinicai.knowledge.LiteratureSearchService.Hit;
import com.example.clinicai.safety.TurnState;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class LiteratureTool {

    private final LiteratureSearchService search;

    public LiteratureTool(LiteratureSearchService search) { this.search = search; }

    @Tool(description = "Search the clinic's approved medical literature (guidelines, reviews, studies). "
            + "Use for ANY health or medical question. Answer only from the returned excerpts and cite their [S..] tags. "
            + "Do NOT use for appointment availability.")
    public String searchMedicalLiterature(
            @ToolParam(description = "A self-contained search question using medical terms") String query,
            ToolContext ctx) {
        List<Hit> hits = search.search(query, 4);
        if (hits.isEmpty()) return "NO_RELEVANT_INFO";

        TurnState turn = AppointmentTools.turn(ctx);
        StringBuilder sb = new StringBuilder();
        for (Hit h : hits) {
            if (turn != null) turn.retrievedTags().add(h.tag());
            Map<String, Object> m = h.meta();
            sb.append('[').append(h.tag()).append("] ")
              .append(val(m, "title", "Untitled"))
              .append(" (").append(val(m, "journal", "journal n/a")).append(", ").append(val(m, "year", "year n/a"))
              .append("; ").append(val(m, "study_type", "study type n/a")).append(")")
              .append(m.get("doi") != null ? " DOI: " + m.get("doi") : "")
              .append(" | section: ").append(val(m, "section", "n/a"))
              .append(m.get("page") != null ? " | page " + m.get("page") : "")
              .append('\n').append(truncate(h.text(), 1200)).append("\n---\n");
        }
        return sb.toString();
    }

    private static String val(Map<String, Object> m, String k, String dflt) {
        Object v = m.get(k);
        return v == null ? dflt : v.toString();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
