
package org.example.lyric.core;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SongDocument;
import org.example.lyric.processor.LanguageProcessor;
import org.example.lyric.translate.TranslationResult;
import org.example.lyric.translate.TranslationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 歌词处理总编排器。
 */
@Service
public class PipelineOrchestrator {

    private final LyricCleaner lyricCleaner;
    private final LanguageDetector languageDetector;
    private final ProcessorRegistry processorRegistry;
    private final TranslationService translationService;

    @Autowired
    public PipelineOrchestrator(
            LyricCleaner lyricCleaner,
            LanguageDetector languageDetector,
            ProcessorRegistry processorRegistry,
            TranslationService translationService) {
        this.lyricCleaner = lyricCleaner;
        this.languageDetector = languageDetector;
        this.processorRegistry = processorRegistry;
        this.translationService = translationService;
    }

    /**
     * 兼容不接入翻译的旧调用方式（单元测试、离线演示）。
     */
    public PipelineOrchestrator(
            LyricCleaner lyricCleaner,
            LanguageDetector languageDetector,
            ProcessorRegistry processorRegistry) {
        this(lyricCleaner, languageDetector, processorRegistry,
                TranslationService.disabled());
    }

    /**
     * 处理整首歌词。
     */
    public SongDocument process(String lyrics, String preferredLanguage) {

        // 1. 清洗歌词
        String cleanedLyrics = lyricCleaner.clean(lyrics);

        if (cleanedLyrics.isBlank()) {
            throw new IllegalArgumentException("歌词内容不能为空");
        }

        // 2. 识别语种
        String languageCode =
                languageDetector.detect(cleanedLyrics, preferredLanguage);

        // 3. 获取对应语言插件
        LanguageProcessor processor =
                processorRegistry.getProcessor(languageCode);

        // 4. 创建歌曲文档
        SongDocument document = new SongDocument();
        document.setTaskId(UUID.randomUUID().toString());
        document.setOriginalLyrics(cleanedLyrics);
        document.setLanguageCode(languageCode);
        document.setCreatedAt(LocalDateTime.now());

        // 5. 逐行调用语言插件，并收集疑难词
        List<LyricLine> resultLines = new ArrayList<>();
        List<String> vocabulary = new ArrayList<>();
        String[] lines = cleanedLyrics.split("\n");

        int lineNumber = 1;
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }

            LyricLine lyricLine = processor.processLine(line);
            lyricLine.setLineNumber(lineNumber++);

            if (lyricLine.getTokens() != null) {
                lyricLine.getTokens().stream()
                        .filter(token -> token.isDifficult())
                        .map(token -> token.getText())
                        .filter(word -> !vocabulary.contains(word))
                        .forEach(vocabulary::add);
            }

            resultLines.add(lyricLine);
        }

        document.setLines(resultLines);
        document.setVocabulary(vocabulary);

        // 6. 逐行翻译：命中缓存直接复用，失败只降级不中断
        translateLines(document, resultLines, languageCode);

        return document;
    }

    private void translateLines(SongDocument document,
                                List<LyricLine> lines,
                                String languageCode) {
        List<String> sourceTexts = new ArrayList<>(lines.size());
        for (LyricLine line : lines) {
            sourceTexts.add(line.getOriginalText());
        }

        try {
            TranslationResult translation =
                    translationService.translate(sourceTexts, languageCode);
            for (int i = 0; i < lines.size(); i++) {
                lines.get(i).setTranslation(translation.translations().get(i));
            }
            document.setWarnings(new ArrayList<>(translation.warnings()));
        } catch (RuntimeException e) {
            // 翻译模块任何异常都不应影响原文与读音
            document.setWarnings(new ArrayList<>(
                    List.of("翻译步骤异常：" + e.getMessage())));
        }
    }
}
