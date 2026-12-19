package com.zifang.mill;

import com.zifang.util.doc.DocDocument;
import com.zifang.util.doc.DocFormat;

import java.util.List;

/** 一次研磨的产出：文档模型 + 各渲染形态按需计算。 */
public record MillOutput(String name, DocFormat format, DocDocument document) {

    public String markdown() {
        return document.toMarkdown();
    }

    public String plainText() {
        return document.toPlainText();
    }

    /** 自研单文件 HTML 阅读器：目录大纲 + 表格/工作簿/幻灯片/图片灯箱，双击即看。 */
    public String html() {
        return MillHtml.render(document, name);
    }

    public String json() {
        return MillJson.toJson(document);
    }

    /** 标题树大纲：侧栏导航与深链定位用。 */
    public List<MillOutline.Node> outline() {
        return MillOutline.build(document);
    }

    public String outlineJson() {
        return MillOutline.toJson(outline());
    }
}
