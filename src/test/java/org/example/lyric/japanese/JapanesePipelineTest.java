package org.example.lyric.japanese;

import org.example.lyric.core.LanguageDetector;
import org.example.lyric.core.LyricCleaner;
import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.core.ProcessorRegistry;
import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SongDocument;
import org.example.lyric.processor.LanguageProcessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 日语插件接入统一流水线的集成测试：自动语种识别、逐行处理、疑难词汇总。
 */
class JapanesePipelineTest {

    private PipelineOrchestrator orchestrator() {
        List<LanguageProcessor> processors = List.of(new JapaneseLanguageProcessor());
        ProcessorRegistry registry = new ProcessorRegistry(processors);
        return new PipelineOrchestrator(new LyricCleaner(), new LanguageDetector(), registry);
    }

    @Test
    void testJapanesePipelineWithAutoDetection() {
        SongDocument document = orchestrator().process(
                "桜の花びらが風に舞う\n君の声が遠く聞こえる", null);

        assertNotNull(document);
        assertEquals("ja", document.getLanguageCode());
        assertEquals(2, document.getLines().size());
        assertFalse(document.getTaskId().isEmpty());

        LyricLine first = document.getLines().get(0);
        assertEquals(1, first.getLineNumber());
        assertFalse(first.getTokens().isEmpty());
        assertFalse(first.getSingUnits().isEmpty());
        assertEquals("桜の花びらが風に舞う", first.getOriginalText());
    }

    @Test
    void testVocabularyCollectsDifficultWords() {
        SongDocument document = orchestrator().process("桜の花びらが風に舞う", "ja");

        assertTrue(document.getVocabulary().contains("桜"));
        assertTrue(document.getVocabulary().contains("花びら"));
        assertFalse(document.getVocabulary().contains("の"));
    }

    @Test
    void testExplicitLanguageOverridesDetection() {
        // 用户手动选日语时，即使歌词里混着英文副歌也走日语插件
        SongDocument document = orchestrator().process("Baby I love you 君の声", "ja");

        assertEquals("ja", document.getLanguageCode());
        assertFalse(document.getLines().get(0).getSingUnits().isEmpty());
    }
}