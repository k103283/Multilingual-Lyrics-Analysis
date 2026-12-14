package org.example.lyric.demo;

import org.example.lyric.core.LanguageDetector;
import org.example.lyric.core.LyricCleaner;
import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.core.ProcessorRegistry;
import org.example.lyric.english.EnglishLanguageProcessor;
import org.example.lyric.japanese.JapaneseLanguageProcessor;
import org.example.lyric.korean.KoreanLanguageProcessor;
import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.SongDocument;
import org.example.lyric.model.Token;
import org.example.lyric.processor.LanguageProcessor;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 手动输入歌词的控制台演示（自查与答辩演示用）。
 *
 * <p>运行方式：在 IDEA 中右键 Run，按提示粘贴歌词，最后单独一行输入 # 回车结束。
 * 语种留空自动识别，中、日、韩、英三套插件都可用。</p>
 *
 * <p>结果同时写入 {@code target/demo-output.txt}（UTF-8），控制台出现乱码时
 * 可以直接打开这个文件复制。</p>
 */
public class LyricsConsoleDemo {

    private static final String END_MARK = "#";

    public static void main(String[] args) throws Exception {
        PipelineOrchestrator orchestrator = createOrchestrator();

        String lyrics = readLyrics();
        if (lyrics.isBlank()) {
            System.out.println("没有读到歌词，程序结束。");
            return;
        }

        SongDocument document = orchestrator.process(lyrics, null);
        String report = render(document);

        System.out.println();
        System.out.println(report);
        writeReport(report);
        System.out.println("（以上结果已同时写入 target/demo-output.txt，控制台乱码时打开该文件即可）");
    }

    /**
     * 把结果额外写一份 UTF-8 文本，规避 Windows 控制台编码问题，也方便直接粘进报告。
     */
    private static void writeReport(String report) {
        try {
            Path output = Path.of("target", "demo-output.txt");
            Files.createDirectories(output.getParent());
            Files.writeString(output, report, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.out.println("（结果写入文件失败，不影响上面的控制台输出：" + e.getMessage() + "）");
        }
    }

    /**
     * 手工装配三个语言插件，不依赖 Spring 容器，方便单文件运行。
     */
    private static PipelineOrchestrator createOrchestrator() {
        List<LanguageProcessor> processors = List.of(
                new JapaneseLanguageProcessor(),
                new KoreanLanguageProcessor(),
                new EnglishLanguageProcessor());
        return new PipelineOrchestrator(
                new LyricCleaner(),
                new LanguageDetector(),
                new ProcessorRegistry(processors));
    }

    /**
     * 从控制台读歌词：支持多行，直到单独一行输入 # 或输入流结束。
     */
    private static String readLyrics() throws Exception {
        System.out.println("请粘贴歌词（可以多行），输入完成后单独一行输入 " + END_MARK + " 回车：");
        System.out.println("------------------------------------------------------------");

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));
        StringBuilder lyrics = new StringBuilder();

        String line;
        while ((line = reader.readLine()) != null) {
            if (END_MARK.equals(line.trim())) {
                break;
            }
            lyrics.append(line).append('\n');
        }

        return lyrics.toString();
    }

    /**
     * 把处理结果排版成便于阅读的文本。
     */
    private static String render(SongDocument document) {
        StringBuilder out = new StringBuilder();

        out.append("语种：").append(languageName(document.getLanguageCode()))
                .append("（").append(document.getLanguageCode()).append("）")
                .append("    共 ").append(document.getLines().size()).append(" 行")
                .append(System.lineSeparator());
        out.append("============================================================")
                .append(System.lineSeparator());

        for (LyricLine line : document.getLines()) {
            out.append("第 ").append(line.getLineNumber()).append(" 行　")
                    .append(line.getOriginalText()).append(System.lineSeparator());

            out.append("　逐词：");
            List<Token> tokens = line.getTokens();
            for (int i = 0; i < tokens.size(); i++) {
                Token token = tokens.get(i);
                if (i > 0) {
                    out.append("  |  ");
                }
                if (token.isDifficult()) {
                    out.append("★");
                }
                out.append(token.getText())
                        .append("[").append(token.getPartOfSpeech()).append("] ");
                if (!token.getPronunciation().isEmpty()) {
                    out.append(token.getPronunciation());
                }
            }
            out.append(System.lineSeparator());

            out.append("　换气：");
            List<SingUnit> units = line.getSingUnits();
            for (SingUnit unit : units) {
                out.append("「").append(unit.getText()).append("」")
                        .append(unit.getSyllableCount()).append(" 拍").append("   ");
            }
            out.append(System.lineSeparator());
            out.append("------------------------------------------------------------")
                    .append(System.lineSeparator());
        }

        if (!document.getVocabulary().isEmpty()) {
            out.append("生词表（★ 标记的词）：");
            out.append(String.join("、", document.getVocabulary()));
            out.append(System.lineSeparator());
        }

        if (!document.getWarnings().isEmpty()) {
            out.append("提示：").append(String.join("；", document.getWarnings()));
            out.append(System.lineSeparator());
        }

        return out.toString();
    }

    private static String languageName(String code) {
        switch (code) {
            case "ja":
                return "日语";
            case "ko":
                return "韩语";
            case "en":
                return "英语";
            default:
                return code;
        }
    }
}