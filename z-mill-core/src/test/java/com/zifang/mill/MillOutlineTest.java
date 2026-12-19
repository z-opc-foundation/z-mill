package com.zifang.mill;

import com.zifang.util.doc.DocBlock;
import com.zifang.util.doc.DocDocument;
import com.zifang.util.doc.DocSpan;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MillOutlineTest {

    @Test
    void nestsHeadingsByLevelAndTracksBlockIndex() {
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Heading(1, "第一章"));
        doc.add(new DocBlock.Paragraph("正文"));
        doc.add(new DocBlock.Heading(2, "1.1 背景"));
        doc.add(new DocBlock.Heading(3, "1.1.1 细节"));
        doc.add(new DocBlock.Heading(2, "1.2 目标"));
        doc.add(new DocBlock.Heading(1, "第二章"));

        List<MillOutline.Node> roots = MillOutline.build(doc);
        assertEquals(2, roots.size());
        MillOutline.Node first = roots.get(0);
        assertEquals("第一章", first.text());
        assertEquals(0, first.blockIndex());
        assertEquals(2, first.children().size());
        assertEquals("1.1 背景", first.children().get(0).text());
        assertEquals(2, first.children().get(0).blockIndex());
        assertEquals(1, first.children().get(0).children().size());
        assertEquals("1.1.1 细节", first.children().get(0).children().get(0).text());
        assertEquals(3, first.children().get(0).children().get(0).blockIndex());
        assertEquals("1.2 目标", first.children().get(1).text());
        assertEquals("第二章", roots.get(1).text());
        assertEquals(5, roots.get(1).blockIndex());
    }

    @Test
    void skippedLevelsAttachToNearestAncestor() {
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Heading(1, "根"));
        doc.add(new DocBlock.Heading(3, "跳级"));
        List<MillOutline.Node> roots = MillOutline.build(doc);
        assertEquals(1, roots.size());
        assertEquals(1, roots.get(0).children().size());
        assertEquals("跳级", roots.get(0).children().get(0).text());
    }

    @Test
    void emptyDocumentAndNonHeadingYieldEmptyOutline() {
        assertTrue(MillOutline.build(new DocDocument()).isEmpty());
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Paragraph("只有正文"));
        assertEquals("[]", MillOutline.toJson(MillOutline.build(doc)));
    }

    @Test
    void outlineJsonEscapesText() {
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Heading(2, List.of(DocSpan.plain("含\"引号\"与\n换行"))));
        String json = MillOutline.toJson(MillOutline.build(doc));
        assertTrue(json.contains("\\\"引号\\\""), json);
        assertTrue(json.contains("\\n换行"), json);
        assertTrue(json.startsWith("[{\"level\":2,\"text\":"), json);
    }

    @Test
    void millOutputExposesOutline() throws Exception {
        Mill mill = new Mill();
        MillOutput out = mill.grind("# 标题\n正文".getBytes(StandardCharsets.UTF_8), "a.md");
        // .md 不是读取格式，按 txt 读入：仍是段落，不抛错
        assertTrue(out.outline().isEmpty());
    }
}
