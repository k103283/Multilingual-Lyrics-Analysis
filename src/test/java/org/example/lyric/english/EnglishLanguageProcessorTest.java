
package org.example.lyric.english;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnglishLanguageProcessorTest {

    private final EnglishLanguageProcessor processor = new EnglishLanguageProcessor();

    @Test
    void testLanguageCode() {
        assertEquals("en", processor.getLanguageCode());
    }

    @Test
    void testBasicLineProducesIpaAndPunctuation() {
        LyricLine line = processor.processLine("Hello, world!");

        assertEquals(4, line.getTokens().size());
        Token hello = token(line, "Hello");
        Token world = token(line, "world");

        assertEquals("həˈloʊ", hello.getPronunciation());
        assertEquals("wɜːrld", world.getPronunciation());
        assertEquals("PUNCT", token(line, ",").getPartOfSpeech());
        assertTrue(token(line, ",").getPronunciation().isEmpty());
    }

    @Test
    void testContractionIsExpandedForPronunciationAndFlagged() {
        LyricLine line = processor.processLine("I don't wanna go");

        Token dont = token(line, "don't");
        assertTrue(dont.hasFlag(EnglishLanguageProcessor.FLAG_CONTRACTION));
        assertEquals("doʊnt", dont.getPronunciation());

        Token wanna = token(line, "wanna");
        assertTrue(wanna.hasFlag(EnglishLanguageProcessor.FLAG_CONTRACTION));
        assertTrue(wanna.getPronunciation().contains("wɑːn"),
                "wanna 应读作 want to 的口语形式");
    }

    @Test
    void testReadDisambiguatesByContext() {
        Token present = token(processor.processLine("I read a book"), "read");
        assertEquals("ɹiːd", present.getPronunciation());
        assertTrue(present.hasFlag(EnglishLanguageProcessor.FLAG_MULTI_PRONUNCIATION));

        Token past = token(processor.processLine("I have read it"), "read");
        assertEquals("ɹed", past.getPronunciation());
    }

    @Test
    void testLiveAndCloseUseContext() {
        assertEquals("laɪv",
                token(processor.processLine("a live show"), "live").getPronunciation());
        assertEquals("lɪv",
                token(processor.processLine("live forever"), "live").getPronunciation());

        assertEquals("kloʊs",
                token(processor.processLine("close to me"), "Close").getPronunciation());
        assertEquals("kloʊz",
                token(processor.processLine("close the door"), "close").getPronunciation());
    }

    @Test
    void testOutOfVocabularyWordFallsBackWithFlag() {
        LyricLine line = processor.processLine("Zephyra sings");

        Token oov = token(line, "Zephyra");
        assertTrue(oov.hasFlag(EnglishLanguageProcessor.FLAG_OOV));
        assertTrue(oov.isDifficult());
        assertFalse(oov.getPronunciation().isEmpty());
    }

    @Test
    void testNumbersArePronounced() {
        Token number = token(processor.processLine("Track 24"), "24");

        assertTrue(number.hasFlag(EnglishLanguageProcessor.FLAG_NUMBER));
        assertFalse(number.getPronunciation().isEmpty());
    }

    @Test
    void testTokenOffsetsPointAtOriginalText() {
        String text = "I don't wanna live forever";
        LyricLine line = processor.processLine(text);

        for (Token token : line.getTokens()) {
            assertEquals(token.getText(),
                    text.substring(token.getStart(), token.getEnd()));
        }
    }

    @Test
    void testPunctuationSplitsSingUnits() {
        List<SingUnit> units = processor.processLine("Hello, world!").getSingUnits();

        assertEquals(2, units.size());
        assertEquals("Hello,", units.get(0).getText());
        assertEquals("world!", units.get(1).getText());
    }

    @Test
    void testLongLineIsSplitBySyllableThreshold() {
        LyricLine line = processor.processLine(
                "When the night is falling down and I am calling out your name");

        List<SingUnit> units = line.getSingUnits();
        assertTrue(units.size() >= 2, "长句应切分为多个演唱单元");

        StringBuilder joined = new StringBuilder();
        for (SingUnit unit : units) {
            assertTrue(unit.getSyllableCount() <= 12,
                    "单元音节数不应超过 12：" + unit.getText());
            assertTrue(unit.getSyllableCount() > 0);
            joined.append(unit.getText()).append(' ');
        }
        assertTrue(joined.toString().contains("When"));
        assertTrue(joined.toString().contains("name"));
    }

    @Test
    void testEveryWordGetsPronunciation() {
        LyricLine line = processor.processLine(
                "She said she'll be there, and I believed every word");

        assertNotNull(line.getTokens());
        for (Token token : line.getTokens()) {
            if (!"PUNCT".equals(token.getPartOfSpeech())) {
                assertNotNull(token.getPronunciation());
                assertFalse(token.getPronunciation().isBlank(),
                        "缺少读音：" + token.getText());
            }
        }
    }

    private Token token(LyricLine line, String text) {
        return line.getTokens().stream()
                .filter(token -> token.getText().equalsIgnoreCase(text))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到词：" + text));
    }
}
