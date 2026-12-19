package com.zifang.mill;

import com.zifang.util.doc.DocBlock;
import com.zifang.util.doc.DocDocument;
import com.zifang.util.doc.DocSpan;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档目录大纲：从标题块提取层级树，供前端侧栏导航、RAG 标题路径与深链定位使用。
 * 层级按「父标题 = 最近一个级别更小的标题」挂接；跳级（h1 → h3）直接挂到最近的上级。
 */
public final class MillOutline {

    /** 一个目录节点：blockIndex 是原文档 blocks 里的下标（前端滚动定位锚点）。 */
    public record Node(int level, String text, int blockIndex, List<Node> children) {
    }

    private MillOutline() {
    }

    public static List<Node> build(DocDocument doc) {
        if (doc == null) {
            return List.of();
        }
        List<Node> roots = new ArrayList<>();
        // 栈保存从根到当前节点的祖先链；每项是 (level, node) 节点引用，children 可变
        List<Node> stack = new ArrayList<>();
        List<DocBlock> blocks = doc.getBlocks();
        for (int i = 0; i < blocks.size(); i++) {
            DocBlock block = blocks.get(i);
            if (!(block instanceof DocBlock.Heading heading)) {
                continue;
            }
            String text = textOf(heading.spans());
            Node node = new Node(heading.level(), text, i, new ArrayList<>());
            while (!stack.isEmpty() && stack.get(stack.size() - 1).level() >= node.level()) {
                stack.remove(stack.size() - 1);
            }
            if (stack.isEmpty()) {
                roots.add(node);
            } else {
                stack.get(stack.size() - 1).children().add(node);
            }
            stack.add(node);
        }
        return roots;
    }

    /** 目录树 → JSON（与 MillJson 同款零依赖手写发射）。 */
    public static String toJson(List<Node> outline) {
        StringBuilder sb = new StringBuilder();
        append(sb, outline);
        return sb.toString();
    }

    private static void append(StringBuilder sb, List<Node> nodes) {
        sb.append('[');
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            Node node = nodes.get(i);
            sb.append("{\"level\":").append(node.level())
                    .append(",\"text\":").append(MillJson.escape(node.text()))
                    .append(",\"blockIndex\":").append(node.blockIndex())
                    .append(",\"children\":");
            append(sb, node.children());
            sb.append('}');
        }
        sb.append(']');
    }

    static String textOf(List<DocSpan> spans) {
        StringBuilder sb = new StringBuilder();
        for (DocSpan span : spans) {
            sb.append(span.text() == null ? "" : span.text());
        }
        return sb.toString().strip();
    }
}
