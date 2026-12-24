# 00 · 总体设计

> 口径截至 2026-12-24 `main`（0.2.0）。README 的「快速开始 / 能力边界 / 构建」是逐条细节的权威位置，本文只讲**架构切分与边界**。

## 1. 这仓解决什么问题

**资料磨坊**——全格式文档 → Markdown / JSON / 纯文本 / HTML（对标 MinerU，路线不同：纯 Java 17、零第三方依赖、JVM 进程内嵌）。输入 14 种：pdf / docx / doc / xlsx / xls / pptx / ppt / rtf / odf / epub / txt / html（含网页 URL 直磨）。

## 2. 模块与依赖方向

| 模块 | 内容 |
|---|---|
| `z-mill-core` | `Mill` 门面（单遍嗅探即读）、`MillOutput`（四形态按需计算 + 大纲）、`MillJson`、`MillHtml`（自研单文件 HTML 阅读器，内联样式与脚本、目录大纲、XSS 安全）、`MillOutline`、`MillChunker`（标题路径分块）、`MillBatch`（有界并行批量台账） |
| `z-mill-cli` | 命令行入口 `com.zifang.mill.cli.Main`；shade 可执行胖 jar `target/z-mill.jar`（合并 14 个读取器 SPI 注册表） |
| `z-mill-web` | 网页磨坊：JDK 内置 HttpServer + 内嵌单页前端（零前端依赖、无 CDN）；手写 multipart 解析；`target/z-mill-web.jar` |

解析本体不在本仓：`Mill` 是 `z-util-doc` 家族（13 件零依赖读取器，`com.zifang.util.doc.DocReader` SPI）之上的研磨层。格式识别与二进制解析能力清单见 z-util。

## 3. 能力边界（v0.2.0）

- 不做版面检测 / 公式识别（深度模型范畴）；扫描件 OCR 通过 `z-llm-gateway` 视觉模型适配器接入（OpenAI 兼容 image_url）。
- 图片提取为字节块，不解析图片内容；加密文档不支持（随 z-util-doc 口径）。
- 依赖 `z-util` 1.2.13+（本地 mvn install；Central 发布受限时 `~/.m2` 即真源）。
