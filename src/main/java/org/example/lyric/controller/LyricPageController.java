package org.example.lyric.controller;

import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.SongDocument;
import org.example.lyric.model.Token;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面控制器：给 Thymeleaf 网页使用，返回页面而不是 JSON。
 *
 * 对应设计文档 3.4 的界面要求：
 * 1. 左右分栏：左侧输入区，右侧结果区
 * 2. 三段式卡片：原文 / 读音 / 译文
 * 3. 样例一键加载
 * 4. 导出 Markdown
 * 5. 打印视图
 * 6. 演唱单元展示
 */
@Controller
public class LyricPageController {

    private final PipelineOrchestrator pipelineOrchestrator;

    /** 内置样例：key -> 展示名 / 语种 / 歌词 */
    private static final List<Map<String, String>> SAMPLES = buildSamples();

    @Autowired
    public LyricPageController(PipelineOrchestrator pipelineOrchestrator) {
        this.pipelineOrchestrator = pipelineOrchestrator;
    }

    private static List<Map<String, String>> buildSamples() {
        List<Map<String, String>> samples = new ArrayList<>();

        // 三首样例的完整歌词放在 resources/samples/ 下，改歌词不必动 Java 代码
        samples.add(sample("ja-yisshokenmei", "一笑懸命", "ja", "日语样例 · 全曲"));
        samples.add(sample("en-full-moon", "Full Moon, Full Life", "en", "英语样例 · 全曲"));
        samples.add(sample("ko-hit-me-up", "Hit Me Up", "ko", "韩语样例 · 全曲"));

        return samples;
    }

    private static Map<String, String> sample(String key, String label, String lang, String hint) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("key", key);
        map.put("label", label);
        map.put("lang", lang);
        map.put("hint", hint);
        map.put("lyrics", readSampleLyrics(key));
        return map;
    }

    /** 从 classpath 的 samples/<key>.txt 读取整首歌词，统一按 UTF-8 解析并去掉首尾空行 */
    private static String readSampleLyrics(String key) {
        String path = "/samples/" + key + ".txt";
        try (java.io.InputStream in = LyricPageController.class.getResourceAsStream(path)) {
            if (in == null) {
                return "";
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** 所有页面都能拿到样例按钮数据 */
    @org.springframework.web.bind.annotation.ModelAttribute("samples")
    public List<Map<String, String>> samples() {
        return SAMPLES;
    }

    /** 落地首页：介绍 + 入口按钮 + 音源/歌词下载外链 */
    @GetMapping("/")
    public String landing(Model model) {
        return "landing";
    }

    /** 解析页：顶部居中导入区，下方为分析结果 */
    @GetMapping("/app")
    public String appPage(Model model) {
        model.addAttribute("inputLyrics", "");
        model.addAttribute("selectedLang", "");
        return "index";
    }

    /** 前端按需取样例歌词（JS 填充导入框，不刷新页面） */
    @GetMapping("/api/sample/{key}")
    @ResponseBody
    public Map<String, String> sampleJson(@PathVariable String key) {
        Map<String, String> out = new LinkedHashMap<>();
        SAMPLES.stream()
                .filter(item -> key.equals(item.get("key")))
                .findFirst()
                .ifPresent(s -> {
                    out.put("label", s.get("label"));
                    out.put("lang", s.get("lang"));
                    out.put("lyrics", s.get("lyrics"));
                });
        return out;
    }

    /** 一键加载样例：页面内通过 /api/sample/{key} 取歌词填充，这里保留直链跳转 */
    @GetMapping("/sample/{key}")
    public String loadSample(@PathVariable String key) {
        return "redirect:/app";
    }

    /** 提交表单 → 单句/整篇预览（左右分栏页面） */
    @PostMapping("/parse-preview")
    public String parsePreview(
            @RequestParam(required = false) String inputLyrics,
            @RequestParam(required = false) String selectLang,
            Model model) {
        return render(model, inputLyrics, selectLang, "index");
    }

    /** 提交表单 → 全文打印视图 */
    @PostMapping("/parse-print")
    public String parsePrint(
            @RequestParam(required = false) String inputLyrics,
            @RequestParam(required = false) String selectLang,
            Model model) {
        return render(model, inputLyrics, selectLang, "fullResult");
    }

    /** 导出 Markdown：按同样的输入重新解析，返回 .md 文件下载 */
    @PostMapping("/export-markdown")
    public ResponseEntity<byte[]> exportMarkdown(
            @RequestParam(required = false) String inputLyrics,
            @RequestParam(required = false) String selectLang) {

        SongDocument doc;
        try {
            doc = pipelineOrchestrator.process(inputLyrics, selectLang);
        } catch (RuntimeException e) {
            String message = "解析失败：" + e.getMessage();
            byte[] body = message.getBytes(StandardCharsets.UTF_8);
            return ResponseEntity.badRequest()
                    .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                    .body(body);
        }

        String markdown = buildMarkdownTable(doc);
        byte[] body = markdown.getBytes(StandardCharsets.UTF_8);

        String fileName = "lyrics-" + doc.getLanguageCode() + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".md";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", fileName);
        headers.setContentType(new MediaType("text", "markdown", StandardCharsets.UTF_8));

        return new ResponseEntity<>(body, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 导出纯文本：按同样的输入重新解析，返回 .txt 文件下载 */
    @PostMapping("/export-text")
    public ResponseEntity<byte[]> exportText(
            @RequestParam(required = false) String inputLyrics,
            @RequestParam(required = false) String selectLang) {

        SongDocument doc;
        try {
            doc = pipelineOrchestrator.process(inputLyrics, selectLang);
        } catch (RuntimeException e) {
            byte[] body = ("解析失败：" + e.getMessage()).getBytes(StandardCharsets.UTF_8);
            return ResponseEntity.badRequest()
                    .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                    .body(body);
        }

        byte[] body = buildPlainText(doc).getBytes(StandardCharsets.UTF_8);

        String fileName = "lyrics-" + doc.getLanguageCode() + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".txt";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", fileName);
        headers.setContentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8));

        return new ResponseEntity<>(body, headers, org.springframework.http.HttpStatus.OK);
    }

    /** 统一执行解析 + 渲染，异常转成页面提示 */
    private String render(Model model, String inputLyrics, String selectLang, String viewName) {

        model.addAttribute("inputLyrics", inputLyrics == null ? "" : inputLyrics);
        model.addAttribute("selectedLang", selectLang == null ? "" : selectLang);

        try {
            SongDocument doc = pipelineOrchestrator.process(inputLyrics, selectLang);
            model.addAttribute("doc", doc);
            model.addAttribute("highlighted", highlight(doc));
        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage() == null ? "解析失败，请检查歌词内容" : e.getMessage());
        }

        return viewName;
    }

    /** 行号 -> 已高亮疑难词的原文 HTML */
    private Map<Integer, String> highlight(SongDocument doc) {
        Map<Integer, String> highlighted = new HashMap<>();
        if (doc.getLines() == null) {
            return highlighted;
        }
        for (LyricLine line : doc.getLines()) {
            highlighted.put(line.getLineNumber(),
                    LineHighlighter.render(line.getOriginalText(), line.getTokens()));
        }
        return highlighted;
    }

    /** 导出形式一：Markdown 表格 */
    private String buildMarkdownTable(SongDocument doc) {
        StringBuilder md = new StringBuilder();

        md.append("# 多语种歌词解析结果\n\n");
        md.append("- 语种：").append(doc.getLanguageCode()).append('\n');
        md.append("- 行数：").append(doc.getLines() == null ? 0 : doc.getLines().size()).append('\n');
        md.append("- 任务编号：").append(doc.getTaskId()).append('\n');
        if (doc.getCreatedAt() != null) {
            md.append("- 处理时间：").append(doc.getCreatedAt()
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append('\n');
        }
        md.append('\n');

        if (doc.getWarnings() != null && !doc.getWarnings().isEmpty()) {
            md.append("> 系统提示：").append(String.join("；", doc.getWarnings())).append("\n\n");
        }

        md.append("| 行号 | 原文 | 读音 | 中文译文 |\n");
        md.append("| --- | --- | --- | --- |\n");

        if (doc.getLines() != null) {
            for (LyricLine line : doc.getLines()) {
                md.append("| ").append(line.getLineNumber())
                        .append(" | ").append(cell(line.getOriginalText()))
                        .append(" | ").append(cell(joinPronunciations(line.getTokens())))
                        .append(" | ").append(cell(isBlank(line.getTranslation()) ? "译文暂缺" : line.getTranslation()))
                        .append(" |\n");
            }
        }
        md.append('\n');

        boolean hasUnits = doc.getLines() != null && doc.getLines().stream()
                .anyMatch(line -> line.getSingUnits() != null && !line.getSingUnits().isEmpty());

        if (hasUnits) {
            md.append("## 演唱单元\n\n");
            md.append("| 行号 | 演唱单元 | 音节数 | 需注意 |\n");
            md.append("| --- | --- | --- | --- |\n");
            for (LyricLine line : doc.getLines()) {
                if (line.getSingUnits() == null) {
                    continue;
                }
                for (SingUnit unit : line.getSingUnits()) {
                    md.append("| ").append(line.getLineNumber())
                            .append(" | ").append(cell(unit.getText()))
                            .append(" | ").append(unit.getSyllableCount())
                            .append(" | ").append(unit.isDifficult() ? "是" : "")
                            .append(" |\n");
                }
            }
            md.append('\n');
        }

        if (doc.getVocabulary() != null && !doc.getVocabulary().isEmpty()) {
            md.append("## 疑难生词\n\n");
            md.append("| 词语 |\n| --- |\n");
            for (String word : doc.getVocabulary()) {
                md.append("| ").append(cell(word)).append(" |\n");
            }
        }

        return md.toString();
    }

    /** 导出形式二：纯文本 */
    private String buildPlainText(SongDocument doc) {
        String rule = "============================================";
        StringBuilder txt = new StringBuilder();

        txt.append("多语种歌词解析结果\n").append(rule).append('\n');
        txt.append("语种：").append(doc.getLanguageCode()).append('\n');
        txt.append("行数：").append(doc.getLines() == null ? 0 : doc.getLines().size()).append('\n');
        txt.append("任务编号：").append(doc.getTaskId()).append('\n');
        if (doc.getCreatedAt() != null) {
            txt.append("处理时间：").append(doc.getCreatedAt()
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append('\n');
        }

        if (doc.getWarnings() != null && !doc.getWarnings().isEmpty()) {
            txt.append("系统提示：").append(String.join("；", doc.getWarnings())).append('\n');
        }
        txt.append(rule).append("\n\n");

        if (doc.getLines() != null) {
            for (LyricLine line : doc.getLines()) {
                txt.append("【第 ").append(line.getLineNumber()).append(" 行】\n");
                txt.append("原文：").append(nullSafe(line.getOriginalText())).append('\n');
                txt.append("读音：").append(joinPronunciations(line.getTokens())).append('\n');
                txt.append("译文：").append(isBlank(line.getTranslation()) ? "译文暂缺" : line.getTranslation())
                        .append('\n');

                String units = joinSingUnits(line.getSingUnits());
                if (!units.isEmpty()) {
                    txt.append("演唱单元：").append(units).append('\n');
                }
                txt.append('\n');
            }
        }

        if (doc.getVocabulary() != null && !doc.getVocabulary().isEmpty()) {
            txt.append(rule).append('\n');
            txt.append("疑难生词：").append(String.join(" / ", doc.getVocabulary())).append('\n');
        }

        return txt.toString();
    }

    /** Markdown 表格单元格转义 */
    private String cell(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("|", "\\|").replace("\r", " ").replace("\n", " ").trim();
    }

    private String joinPronunciations(List<Token> tokens) {
        if (tokens == null || tokens.isEmpty()) {
            return "—";
        }
        StringBuilder sb = new StringBuilder();
        for (Token token : tokens) {
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append(isBlank(token.getPronunciation()) ? "—" : token.getPronunciation());
        }
        return sb.toString();
    }

    private String joinSingUnits(List<SingUnit> units) {
        if (units == null || units.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (SingUnit unit : units) {
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append(unit.getText()).append('(').append(unit.getSyllableCount()).append("音节)");
        }
        return sb.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
