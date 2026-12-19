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

class MillHtmlTest {

    @Test
    void rendersSelfContainedHtmlWithDataScripts() {
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Heading(1, "报告"));
        doc.add(new DocBlock.Paragraph(List.of(DocSpan.plain("粗体").withBold())));
        doc.add(new DocBlock.Table(List.of(new DocBlock.Table.Row(
                List.of(DocBlock.Table.Cell.of("列")), true))));
        String html = MillHtml.render(doc, "报告.docx");
        assertTrue(html.startsWith("<!DOCTYPE html>"), html.substring(0, 40));
        assertTrue(html.contains("<title>报告.docx</title>"));
        assertTrue(html.contains("id=\"doc-data\""), "缺少内嵌文档数据");
        assertTrue(html.contains("id=\"images-data\""), "缺少内嵌图片表");
        assertTrue(html.contains("目录大纲"));
        assertTrue(html.contains("\"type\":\"heading\""));
        assertFalse(html.contains("cdn."), "不允许外链脚本样式");
        assertFalse(html.contains("http://"), "不允许外部资源");
    }

    @Test
    void embeddedJsonIsScriptSafe() {
        String safe = MillHtml.safeInlineJson("{\"a\":\"</script><script>x&y\\u2028\"}");
        assertFalse(safe.contains("</script>"));
        assertFalse(safe.contains("<"));
        assertFalse(safe.contains(">"));
        assertFalse(safe.contains("&"));
        assertFalse(safe.contains("\u2028"));
        assertTrue(safe.contains("\\u003c/script\\u003e"));
    }

    @Test
    void pageTitleIsEscaped() {
        DocDocument doc = new DocDocument();
        String html = MillHtml.render(doc, "<script>alert(1)</script>.html");
        assertFalse(html.contains("<title><script>"), "标题未转义");
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    }

    @Test
    void imagesAreEmbeddedAsDataUrisKeyedByName() {
        DocDocument doc = new DocDocument();
        byte[] bytes = new byte[]{1, 2, 3};
        doc.add(new DocBlock.Image("pic.png", "image/png", bytes, null, null));
        String html = MillHtml.render(doc, "x");
        assertTrue(html.contains("\"pic.png\":\"data:image/png;base64,"), "图片未内嵌");
    }

    @Test
    void sheetsAndSlidesSurviveIntoHtmlData() {
        DocDocument doc = new DocDocument();
        doc.add(new DocBlock.Sheet("Sheet1", List.of(new DocBlock.Sheet.SheetRow(1,
                List.of(DocBlock.Sheet.SheetCell.of(0, DocBlock.Sheet.CellType.NUMBER, "42")))), false));
        doc.add(new DocBlock.Slides(List.of(new DocBlock.Slides.Slide(1, "封面",
                List.of(new DocBlock.Paragraph("内容"))))));
        String html = MillHtml.render(doc, "x");
        assertTrue(html.contains("\"type\":\"sheet\""));
        assertTrue(html.contains("\"type\":\"slides\""));
        assertTrue(html.contains("buildSheet"));
        assertTrue(html.contains("colLetter"));
    }

    @Test
    void outputHtmlUsesSelfDevelopedRenderer() throws Exception {
        Mill mill = new Mill();
        MillOutput out = mill.grind("第一段\n\n第二段".getBytes(StandardCharsets.UTF_8), "笔记.txt");
        String html = out.html();
        assertTrue(html.contains("id=\"doc-data\""));
        assertTrue(html.contains("第一段"));
        assertEquals("笔记.txt", out.name());
    }
}
