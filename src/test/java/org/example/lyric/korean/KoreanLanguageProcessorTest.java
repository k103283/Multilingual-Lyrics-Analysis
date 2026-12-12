
package org.example.lyric.korean;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.Token;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanLanguageProcessorTest {

    private final KoreanLanguageProcessor processor =
            new KoreanLanguageProcessor();

    @Test
    void testLanguageCode() {
        assertEquals("ko", processor.getLanguageCode());
    }

    @Test
    void testProcessKoreanLine() {
        LyricLine line = processor.processLine("안녕하세요");

        assertNotNull(line);
        assertEquals("안녕하세요", line.getOriginalText());
        assertFalse(line.getTokens().isEmpty());
    }

    @Test
    void testPronunciationGeneration() {
        LyricLine line = processor.processLine("사랑해요");

        for (Token token : line.getTokens()) {
            assertNotNull(token.getPronunciation());
            assertFalse(token.getPronunciation().isEmpty());
        }
    }

    @Test
    void testSingUnitGeneration() {
        LyricLine line = processor.processLine("나는 노래한다");

        assertNotNull(line.getSingUnits());
        assertFalse(line.getSingUnits().isEmpty());
    }

    @Test
    void testSingUnitSyllableCount() {
        LyricLine line = processor.processLine("나는 너를 사랑해");

        assertNotNull(line.getSingUnits());
        assertFalse(line.getSingUnits().isEmpty());

        for (org.example.lyric.model.SingUnit unit : line.getSingUnits()) {
            assertTrue(unit.getSyllableCount() <= 4,
                    "演唱单元不应超过4个音节");
        }
    }

    @Test
    void testDifficultWordMarking() {
        LyricLine line = processor.processLine("대한민국");

        assertNotNull(line.getTokens());
        assertFalse(line.getTokens().isEmpty());

        boolean hasDifficultWord = line.getTokens()
                .stream()
                .anyMatch(Token::isDifficult);

        assertTrue(hasDifficultWord, "应识别并标记疑难词");
    }
    @Test
    void testFullKoreanLyricLine() {
        KoreanLanguageProcessor processor = new KoreanLanguageProcessor();

        LyricLine line = processor.processLine("나는 너를 사랑해");

        assertNotNull(line.getTokens());
        assertFalse(line.getTokens().isEmpty());
        assertNotNull(line.getSingUnits());
        assertFalse(line.getSingUnits().isEmpty());

        for (Token token : line.getTokens()) {
            assertNotNull(token.getPronunciation());
            assertFalse(token.getPronunciation().isEmpty());
        }
    }
}
