
package org.example.lyric.english;

import org.example.lyric.core.LanguageDetector;
import org.example.lyric.core.LyricCleaner;
import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.core.ProcessorRegistry;
import org.example.lyric.model.SongDocument;
import org.example.lyric.translate.TranslationCache;
import org.example.lyric.translate.TranslationProperties;
import org.example.lyric.translate.TranslationProvider;
import org.example.lyric.translate.TranslationService;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnglishPipelineTest {

    @Test
    void testEnglishPipelineWithoutTranslation() {
        PipelineOrchestrator orchestrator = new PipelineOrchestrator(
                new LyricCleaner(),
                new LanguageDetector(),
                new ProcessorRegistry(List.of(new EnglishLanguageProcessor()))
        );

        SongDocument document = orchestrator.process(
                "Hello, world\nI don't wanna live forever", "en");

        assertEquals("en", document.getLanguageCode());
        assertEquals(2, document.getLines().size());
        assertFalse(document.getTaskId().isEmpty());
        assertFalse(document.getLines().get(0).getSingUnits().isEmpty());
        assertTrue(document.getWarnings().stream()
                .anyMatch(warning -> warning.contains("翻译功能未启用")));
        assertEquals("", document.getLines().get(0).getTranslation());
    }

    @Test
    void testEnglishPipelineWithTranslation() {
        FakeProvider provider = new FakeProvider();
        TranslationProperties properties = new TranslationProperties();
        properties.setEnabled(true);

        TranslationService translationService = new TranslationService(
                provider, new MemoryCache(), properties);

        PipelineOrchestrator orchestrator = new PipelineOrchestrator(
                new LyricCleaner(),
                new LanguageDetector(),
                new ProcessorRegistry(List.of(new EnglishLanguageProcessor())),
                translationService
        );

        SongDocument document = orchestrator.process(
                "Hello, world\nI love you", "en");

        assertEquals("译:Hello, world", document.getLines().get(0).getTranslation());
        assertEquals("译:I love you", document.getLines().get(1).getTranslation());
        assertEquals(1, provider.batchCalls, "两行应合并为一次批量请求");
        assertNotNull(document.getWarnings());
    }

    @Test
    void testPipelineRoutesEnglishAutomatically() {
        PipelineOrchestrator orchestrator = new PipelineOrchestrator(
                new LyricCleaner(),
                new LanguageDetector(),
                new ProcessorRegistry(List.of(new EnglishLanguageProcessor()))
        );

        SongDocument document = orchestrator.process("Hello, world", null);
        assertEquals("en", document.getLanguageCode());
    }

    private static final class FakeProvider implements TranslationProvider {

        private int batchCalls;

        @Override
        public String translate(String text, String languageCode) {
            return "译:" + text;
        }

        @Override
        public List<String> translateBatch(List<String> texts, String languageCode) {
            batchCalls++;
            return texts.stream().map(text -> "译:" + text).toList();
        }
    }

    private static final class MemoryCache implements TranslationCache {

        private final Map<String, String> values = new HashMap<>();

        @Override
        public Optional<String> get(String languageCode, String source) {
            return Optional.ofNullable(values.get(languageCode + "\u0001" + source));
        }

        @Override
        public void put(String languageCode, String source, String translated) {
            values.put(languageCode + "\u0001" + source, translated);
        }

        @Override
        public void putAll(String languageCode, Map<String, String> entries) {
            entries.forEach((source, translated) -> put(languageCode, source, translated));
        }

        @Override
        public int size() {
            return values.size();
        }
    }
}
