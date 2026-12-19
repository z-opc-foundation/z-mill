package com.zifang.mill;

import com.zifang.util.doc.DocBlock;
import com.zifang.util.doc.DocDocument;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 自研单文件 HTML 阅读器：把结构化文档（含图片、表格、工作簿、幻灯片）装进一份
 * 自带样式与脚本的静态网页，双击即看，不依赖任何外部 CDN。
 *
 * <p>与 z-util-doc 的最小 HTML 导出不同，这里保留完整排版与交互：目录大纲侧栏、
 * 行内样式、合并单元格、工作簿行列号与公式标记、幻灯片分页、图片灯箱。
 * 所有文本经 DOM textContent 渲染，链接只放行 http/https/mailto/#，防 XSS。</p>
 */
public final class MillHtml {

    private MillHtml() {
    }

    public static String render(DocDocument doc, String title) {
        String docJson = safeInlineJson(MillJson.toJson(doc));
        String imagesJson = safeInlineJson(imagesJson(doc));
        String pageTitle = escapeHtml(title == null || title.isBlank() ? "z-mill 文档" : title);
        return TEMPLATE
                .replace("__PAGE_TITLE__", pageTitle)
                .replace("__DOC_JSON__", docJson)
                .replace("__IMAGES_JSON__", imagesJson);
    }

    private static String imagesJson(DocDocument doc) {
        List<DocBlock.Image> images = new ArrayList<>();
        collect(doc.getBlocks(), images);
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (DocBlock.Image image : images) {
            if (image.data() == null || image.data().length == 0) {
                continue;
            }
            String key = image.name() == null ? "" : image.name();
            if (sb.indexOf(MillJson.escape(key) + ":") >= 0) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            first = false;
            String mime = image.mimeType() == null || image.mimeType().isBlank()
                    ? "application/octet-stream" : image.mimeType();
            sb.append(MillJson.escape(key)).append(':')
                    .append(MillJson.escape("data:" + mime + ";base64,"
                            + Base64.getEncoder().encodeToString(image.data())));
        }
        sb.append('}');
        return sb.toString();
    }

    private static void collect(List<DocBlock> blocks, List<DocBlock.Image> out) {
        for (DocBlock block : blocks) {
            if (block instanceof DocBlock.Image image) {
                out.add(image);
            } else if (block instanceof DocBlock.Table table) {
                for (DocBlock.Table.Row row : table.rows()) {
                    for (DocBlock.Table.Cell cell : row.cells()) {
                        collect(cell.blocks(), out);
                    }
                }
            } else if (block instanceof DocBlock.Slides slides) {
                for (DocBlock.Slides.Slide slide : slides.slides()) {
                    collect(slide.blocks(), out);
                }
            }
        }
    }

    /** 嵌进 &lt;script&gt; 的 JSON 必须屏蔽 HTML 敏感字符与行分隔符，防止提前闭合脚本标签。 */
    static String safeInlineJson(String json) {
        StringBuilder sb = new StringBuilder(json.length() + 16);
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            switch (c) {
                case '<' -> sb.append("\\u003c");
                case '>' -> sb.append("\\u003e");
                case '&' -> sb.append("\\u0026");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escapeHtml(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '&' -> sb.append("&amp;");
                case '"' -> sb.append("&quot;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static final String TEMPLATE = """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>__PAGE_TITLE__</title>
            <style>
            :root {
              --bg: #f5f6fa; --panel: #ffffff; --line: #e4e7ef; --ink: #1d2333; --ink2: #6b7280;
              --accent: #4f6ef7; --accent-soft: #eef1ff; --mono: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
              --fs: 15px;
            }
            * { box-sizing: border-box; }
            html, body { margin: 0; height: 100%; }
            body { background: var(--bg); color: var(--ink); font: var(--fs)/1.8 -apple-system, "PingFang SC", "Microsoft YaHei", "Segoe UI", sans-serif; }
            .layout { display: grid; grid-template-columns: 250px minmax(0, 1fr); min-height: 100%; }
            .layout.no-outline { grid-template-columns: minmax(0, 1fr); }
            .layout.no-outline aside { display: none; }
            aside { background: var(--panel); border-right: 1px solid var(--line); padding: 18px 12px 40px; position: sticky; top: 0; max-height: 100vh; overflow: auto; }
            aside .brand { font-size: 13px; font-weight: 700; color: var(--accent); letter-spacing: .5px; padding: 0 8px 10px; border-bottom: 1px solid var(--line); margin-bottom: 10px; }
            aside a { display: block; color: var(--ink); text-decoration: none; font-size: 13px; line-height: 1.5; padding: 4px 8px; border-radius: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
            aside a:hover { background: var(--accent-soft); color: var(--accent); }
            main { padding: 22px 34px 60px; min-width: 0; }
            .doc { max-width: 860px; margin: 0 auto; background: var(--panel); border: 1px solid var(--line); border-radius: 14px; padding: 30px 38px 46px; }
            .doc h1, .doc h2, .doc h3, .doc h4, .doc h5, .doc h6 { line-height: 1.4; margin: 1.15em 0 .5em; scroll-margin-top: 16px; }
            .doc h1 { font-size: 1.55em; border-bottom: 1px solid var(--line); padding-bottom: .25em; }
            .doc h2 { font-size: 1.32em; } .doc h3 { font-size: 1.16em; } .doc h4 { font-size: 1.04em; }
            .doc p { margin: .6em 0; white-space: pre-wrap; }
            .doc ul, .doc ol { margin: .5em 0; padding-left: 1.6em; }
            .doc li { white-space: pre-wrap; margin: .2em 0; }
            .doc blockquote { margin: .8em 0; padding: 8px 16px; border-left: 3px solid #c7d2fe; background: var(--accent-soft); border-radius: 0 8px 8px 0; color: #3b4256; white-space: pre-wrap; }
            .doc pre { background: #f6f7fb; border: 1px solid var(--line); border-radius: 8px; padding: 12px 14px; overflow: auto; }
            .doc pre code { font-family: var(--mono); font-size: .85em; }
            .doc code { font-family: var(--mono); font-size: .88em; background: #f1f3f9; border-radius: 4px; padding: 1px 5px; }
            .doc pre code { background: none; padding: 0; }
            .doc a { color: var(--accent); }
            .doc table { border-collapse: collapse; margin: .8em 0; font-size: .9em; max-width: 100%; }
            .doc th, .doc td { border: 1px solid var(--line); padding: 5px 11px; vertical-align: top; }
            .doc th { background: #f4f6fd; font-weight: 600; }
            .doc td p, .doc th p { margin: 0; }
            .imgwrap { text-align: center; margin: 14px 0; }
            .imgwrap img { max-width: 100%; border-radius: 10px; border: 1px solid var(--line); cursor: zoom-in; }
            .imgmiss { display: inline-block; background: #f1f3f9; border: 1px dashed var(--line); border-radius: 6px; padding: 4px 14px; font-size: .8em; color: var(--ink2); }
            .sheet-head { margin: 1.3em 0 .4em; font-size: .95em; color: var(--ink2); font-weight: 700; }
            .sheet-scroll { overflow-x: auto; border: 1px solid var(--line); border-radius: 8px; }
            table.sheet { margin: 0; font-size: .85em; border: none; }
            table.sheet th, table.sheet td { padding: 4px 9px; white-space: nowrap; }
            table.sheet thead th { position: sticky; top: 0; background: #eef1ff; }
            table.sheet td.num { text-align: right; font-variant-numeric: tabular-nums; }
            table.sheet td.formula { font-style: italic; color: #2f3b6e; }
            table.sheet td.rownum { background: #f4f6fd; color: var(--ink2); text-align: center; }
            .slide { border: 1px solid var(--line); border-radius: 12px; padding: 16px 22px; margin: 16px 0; background: #fcfcff; }
            .slide .slno { font-size: .7em; color: var(--ink2); letter-spacing: 1.2px; }
            .slide h2 { margin-top: .3em; }
            .lightbox { position: fixed; inset: 0; background: rgba(15,18,32,.85); display: none; align-items: center; justify-content: center; z-index: 50; cursor: zoom-out; }
            .lightbox.on { display: flex; }
            .lightbox img { max-width: 92vw; max-height: 92vh; border-radius: 8px; }
            @media print { aside { display: none; } .layout { display: block; } .doc { border: none; padding: 0; } }
            </style>
            </head>
            <body>
            <div class="layout" id="layout">
              <aside>
                <div class="brand">目录大纲</div>
                <nav id="outline"></nav>
              </aside>
              <main><article class="doc" id="doc"></article></main>
            </div>
            <div class="lightbox" id="lightbox"><img alt=""></div>
            <script type="application/json" id="doc-data">__DOC_JSON__</script>
            <script type="application/json" id="images-data">__IMAGES_JSON__</script>
            <script>
            "use strict";
            const doc = JSON.parse(document.getElementById("doc-data").textContent || "{}");
            const images = JSON.parse(document.getElementById("images-data").textContent || "{}");
            const root = document.getElementById("doc");
            const outlineBox = document.getElementById("outline");
            const lightbox = document.getElementById("lightbox");

            function safeHref(url) {
              if (!url) return null;
              const u = String(url).trim();
              if (/^(https?:|mailto:)/i.test(u) || (u.startsWith("#") && !u.startsWith("//"))) return u;
              return null;
            }

            function spansTo(nodes, spans) {
              (spans || []).forEach(function (s) {
                let el = document.createTextNode(s.text == null ? "" : String(s.text));
                if (s.mono) { const c = document.createElement("code"); c.appendChild(el); el = c; }
                if (s.strike) { const d = document.createElement("del"); d.appendChild(el); el = d; }
                if (s.italic) { const i = document.createElement("em"); i.appendChild(el); el = i; }
                if (s.bold) { const b = document.createElement("strong"); b.appendChild(el); el = b; }
                const href = s.link ? safeHref(s.link) : null;
                if (href) {
                  const a = document.createElement("a");
                  a.href = href;
                  a.target = href.startsWith("#") ? "_self" : "_blank";
                  a.rel = "noreferrer";
                  a.appendChild(el);
                  el = a;
                }
                nodes.push(el);
              });
            }

            function imageWrap(name) {
              const wrap = document.createElement("div");
              wrap.className = "imgwrap";
              const src = images[name || ""] || "";
              if (src) {
                const img = document.createElement("img");
                img.src = src;
                img.alt = name || "图片";
                img.loading = "lazy";
                img.addEventListener("click", function () {
                  lightbox.querySelector("img").src = src;
                  lightbox.classList.add("on");
                });
                wrap.appendChild(img);
              } else {
                const miss = document.createElement("span");
                miss.className = "imgmiss";
                miss.textContent = name || "图片";
                wrap.appendChild(miss);
              }
              return wrap;
            }

            function buildTable(t) {
              const table = document.createElement("table");
              const tbody = document.createElement("tbody");
              (t.rows || []).forEach(function (row) {
                const tr = document.createElement("tr");
                (row.cells || []).forEach(function (cell) {
                  const td = document.createElement(row.header ? "th" : "td");
                  if (cell.colspan > 1) td.colSpan = cell.colspan;
                  if (cell.rowspan > 1) td.rowSpan = cell.rowspan;
                  const blocks = Array.isArray(cell.blocks) ? cell.blocks : (cell.blocks ? [cell.blocks] : []);
                  blocks.forEach(function (b) { appendBlock(td, b); });
                  tr.appendChild(td);
                });
                tbody.appendChild(tr);
              });
              table.appendChild(tbody);
              return table;
            }

            function colLetter(i) {
              let s = "";
              let n = i;
              do { s = String.fromCharCode(65 + (n % 26)) + s; n = Math.floor(n / 26) - 1; } while (n >= 0);
              return s;
            }

            function buildSheet(s) {
              const frag = document.createDocumentFragment();
              if (s.name) {
                const head = document.createElement("div");
                head.className = "sheet-head";
                head.textContent = s.name + (s.hidden ? "（隐藏）" : "");
                frag.appendChild(head);
              }
              const rows = s.rows || [];
              let maxCol = 0;
              rows.forEach(function (r) { (r.cells || []).forEach(function (c) { maxCol = Math.max(maxCol, c.column + (c.colspan || 1)); }); });
              const scroll = document.createElement("div");
              scroll.className = "sheet-scroll";
              const table = document.createElement("table");
              table.className = "sheet";
              const thead = document.createElement("thead");
              const hr = document.createElement("tr");
              const corner = document.createElement("th");
              corner.textContent = "#";
              hr.appendChild(corner);
              for (let i = 0; i < maxCol; i++) {
                const th = document.createElement("th");
                th.textContent = colLetter(i);
                hr.appendChild(th);
              }
              thead.appendChild(hr);
              table.appendChild(thead);
              const tbody = document.createElement("tbody");
              rows.forEach(function (row) {
                const tr = document.createElement("tr");
                const no = document.createElement("td");
                no.className = "rownum";
                no.textContent = row.index;
                tr.appendChild(no);
                const byCol = {};
                (row.cells || []).forEach(function (c) { byCol[c.column] = c; });
                for (let i = 0; i < maxCol; i++) {
                  const td = document.createElement("td");
                  const c = byCol[i];
                  if (c) {
                    td.textContent = c.text == null ? "" : String(c.text);
                    if (c.type === "NUMBER") td.className = "num";
                    if (c.type === "FORMULA") {
                      td.className = "formula";
                      td.title = "=" + (c.formula || "");
                    }
                    if (c.colspan > 1) td.colSpan = c.colspan;
                    if (c.rowspan > 1) td.rowSpan = c.rowspan;
                  }
                  tr.appendChild(td);
                }
                tbody.appendChild(tr);
              });
              table.appendChild(tbody);
              scroll.appendChild(table);
              frag.appendChild(scroll);
              return frag;
            }

            function appendBlocks(container, blocks) {
              let list = null; let listOrdered = null; let listKey = -1;
              (blocks || []).forEach(function (b, idx) {
                if (b.type === "list-item") {
                  const key = (b.level || 0) * 2 + (b.ordered ? 1 : 0);
                  if (!list || key !== listKey) {
                    list = document.createElement(b.ordered ? "ol" : "ul");
                    listKey = key;
                    container.appendChild(list);
                  }
                  const li = document.createElement("li");
                  spansTo(li, b.spans);
                  list.appendChild(li);
                  return;
                }
                list = null;
                appendBlock(container, b, idx);
              });
            }

            function appendBlock(container, b, blockIndex) {
              if (!b || !b.type) return;
              if (b.type === "paragraph") {
                const p = document.createElement("p");
                spansTo(p, b.spans);
                container.appendChild(p);
              } else if (b.type === "heading") {
                const h = document.createElement("h" + Math.min(6, Math.max(1, b.level || 1)));
                spansTo(h, b.spans);
                if (blockIndex != null) h.id = "block-" + blockIndex;
                container.appendChild(h);
              } else if (b.type === "list-item") {
                appendBlocks(container, [b]);
              } else if (b.type === "quote") {
                const q = document.createElement("blockquote");
                spansTo(q, b.spans);
                container.appendChild(q);
              } else if (b.type === "code") {
                const pre = document.createElement("pre");
                const code = document.createElement("code");
                code.textContent = b.text == null ? "" : String(b.text);
                pre.appendChild(code);
                container.appendChild(pre);
              } else if (b.type === "table") {
                container.appendChild(buildTable(b));
              } else if (b.type === "image") {
                container.appendChild(imageWrap(b.name));
              } else if (b.type === "sheet") {
                container.appendChild(buildSheet(b));
              } else if (b.type === "slides") {
                (b.slides || []).forEach(function (sl) {
                  const sec = document.createElement("section");
                  sec.className = "slide";
                  const no = document.createElement("div");
                  no.className = "slno";
                  no.textContent = "SLIDE " + sl.index;
                  sec.appendChild(no);
                  if (sl.title) {
                    const t = document.createElement("h2");
                    t.textContent = sl.title;
                    sec.appendChild(t);
                  }
                  appendBlocks(sec, sl.blocks || []);
                  container.appendChild(sec);
                });
              }
            }

            function buildOutline() {
              const items = [];
              (doc.blocks || []).forEach(function (b, i) {
                if (b.type !== "heading") return;
                const text = (b.spans || []).map(function (s) { return s.text || ""; }).join("").trim();
                if (!text) return;
                items.push({ level: Math.min(6, Math.max(1, b.level || 1)), text: text, index: i });
              });
              const layout = document.getElementById("layout");
              if (!items.length) { layout.classList.add("no-outline"); return; }
              items.forEach(function (it) {
                const a = document.createElement("a");
                a.href = "#block-" + it.index;
                a.textContent = it.text;
                a.style.paddingLeft = (8 + (it.level - 1) * 14) + "px";
                a.addEventListener("click", function (e) {
                  e.preventDefault();
                  const target = document.getElementById("block-" + it.index);
                  if (target) target.scrollIntoView({ behavior: "smooth", block: "start" });
                });
                outlineBox.appendChild(a);
              });
            }

            appendBlocks(root, doc.blocks || []);
            buildOutline();
            lightbox.addEventListener("click", function () { lightbox.classList.remove("on"); });
            </script>
            </body>
            </html>
            """;
}
