
package org.example.lyric.korean;

import org.example.lyric.core.LanguageDetector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KoreanLanguageIntegrationTest {

    private final LanguageDetector detector = new LanguageDetector();
    private final KoreanLanguageProcessor processor =
            new KoreanLanguageProcessor();

    @Test
    void testKoreanLanguageDetection() {
        assertEquals("ko", detector.detect("안녕하세요", null));
    }

    @Test
    void testManualLanguageSelection() {
        assertEquals("ko", detector.detect("Hello world", "ko"));
    }

    @Test
    void testProcessorLanguageCode() {
        assertEquals("ko", processor.getLanguageCode());
    }
}
