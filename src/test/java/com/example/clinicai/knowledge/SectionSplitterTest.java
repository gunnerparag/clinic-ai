package com.example.clinicai.knowledge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SectionSplitterTest {

    @Test void dropsReferencesAndKeepsPageAndSection() {
        String text = """
            <<<PAGE 1>>>
            Abstract
            This randomized trial evaluated the effect of regular exercise on blood pressure in adults over twelve weeks.
            <<<PAGE 2>>>
            Results
            Systolic blood pressure fell by an average of five points in the intervention group compared with controls.
            References
            1. Someone A. A paper that must not be embedded. J Example. 2019.
            """;
        var docs = new SectionSplitter().split(text, Map.of("tag", "S1"));
        assertFalse(docs.isEmpty());
        assertTrue(docs.stream().noneMatch(d -> d.getText().contains("must not be embedded")));
        assertTrue(docs.stream().anyMatch(d -> "Results".equals(d.getMetadata().get("section"))
                && Integer.valueOf(2).equals(d.getMetadata().get("page"))));
        assertTrue(docs.stream().allMatch(d -> "S1".equals(d.getMetadata().get("tag"))));
    }
}
