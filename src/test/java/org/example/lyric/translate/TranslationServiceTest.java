package org.example.lyric.translate;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TranslationServiceTest {

    @Test
    void testBatchTranslationFillsEveryLine() {
        RecordingProvider provider = new RecordingProvider();
        TranslationService service = service(provider);

        List<String> lines = List.of("Hello", "I love you", "Goodbye");
        TranslationResult result = service.translate(lines, "en");

        assertEquals(3, result.translations().size());
        assertEquals("译:Hello", result.translations().get(0));
        assertEquals("译:I love you", result.translations().get(1));
        assertEquals("译:Goodbye", result.translations().get(2));
        assertEquals(1, provider.batchCalls.get());
        assertTrue(result.warnings().isEmpty());
    }

    @Test
    void testCachePreventsSecondProviderCall() {
        RecordingProvider provider = new RecordingProvider();
        TranslationService service = service(provider);

        List<String> lines = List.of("Hello", "Hello", "world");
        TranslationResult first = service.translate(lines, "en");
        assertEquals("译:Hello", first.translations().get(0));
        assertEquals("译:Hello", first.translations().get(1));

        provider.reset();
        TranslationResult second = service.translate(lines, "en");

        assertEquals("译:Hello", second.translations().get(0));
        assertEquals(0, provider.batchCalls.get(), "命中缓存后不应再调用接口");
        assertEquals("译:world", second.translations().get(2));
    }

    @Test
    void testFailureDegradesToEmptyTranslations() {
        TranslationService service = service(new FailingProvider());

        TranslationResult result = service.translate(
                List.of("Hello", "world"), "en");

        assertEquals(2, result.translations().size());
        assertEquals("", result.translations().get(0));
        assertEquals("", result.translations().get(1));
        assertFalse(result.warnings().isEmpty());
        assertTrue(result.warnings().stream()
                .anyMatch(warning -> warning.contains("翻译接口调用失败")));
    }

    @Test
    void testBatchMismatchFallsBackToPerLineRequests() {
        MismatchedBatchProvider provider = new MismatchedBatchProvider();
        TranslationService service = service(provider);

        TranslationResult result = service.translate(
                List.of("Hello", "world"), "en");

        assertEquals("译:Hello", result.translations().get(0));
        assertEquals("译:world", result.translations().get(1));
        assertEquals(2, provider.singleCalls.get());
        assertTrue(result.warnings().stream()
                .anyMatch(warning -> warning.contains("逐行")));
    }

    @Test
    void testBlankLinesAndDuplicates() {
        RecordingProvider provider = new RecordingProvider();
        TranslationService service = service(provider);

        TranslationResult result = service.translate(
                List.of("Hello", "", "Hello", "  "), "en");

        assertEquals(4, result.translations().size());
        assertEquals("译:Hello", result.translations().get(0));
        assertEquals("", result.translations().get(1));
        assertEquals("译:Hello", result.translations().get(2));
        assertEquals("", result.translations().get(3));
        assertEquals(1, provider.batchCalls.get());
    }

    @Test
    void testDisabledServiceReturnsEmptyWithWarning() {
        TranslationProperties properties = new TranslationProperties();
        properties.setEnabled(false);
        TranslationService service = new TranslationService(
                new RecordingProvider(), new MemoryCache(), properties);

        TranslationResult result = service.translate(List.of("Hello"), "en");

        assertEquals("", result.translations().get(0));
        assertTrue(result.warnings().get(0).contains("未启用"));
    }

    private TranslationService service(TranslationProvider provider) {
        TranslationProperties properties = new TranslationProperties();
        properties.setEnabled(true);
        properties.setMemoryCacheEnabled(true);
        return new TranslationService(provider, new MemoryCache(), properties);
    }

    private static class RecordingProvider implements TranslationProvider {

        private final AtomicInteger batchCalls = new AtomicInteger();

        @Override
        public String translate(String text, String languageCode) {
            return "译:" + text;
        }

        @Override
        public List<String> translateBatch(List<String> texts, String languageCode) {
            batchCalls.incrementAndGet();
            List<String> results = new ArrayList<>(texts.size());
            for (String text : texts) {
                results.add("译:" + text);
            }
            return results;
        }

        void reset() {
            batchCalls.set(0);
        }
    }

    private static final class FailingProvider implements TranslationProvider {

        @Override
        public String translate(String text, String languageCode)
                throws TranslationException {
            throw new TranslationException("模拟网络异常");
        }

        @Override
        public List<String> translateBatch(List<String> texts, String languageCode)
                throws TranslationException {
            throw new TranslationException("模拟网络异常");
        }
    }

    private static final class MismatchedBatchProvider implements TranslationProvider {

        private final AtomicInteger singleCalls = new AtomicInteger();

        @Override
        public String translate(String text, String languageCode) {
            singleCalls.incrementAndGet();
            return "译:" + text;
        }

        @Override
        public List<String> translateBatch(List<String> texts, String languageCode) {
            return List.of("只有一行");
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
