package org.example.lyric.japanese;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JapaneseLanguageProcessorTest {

    private final JapaneseLanguageProcessor processor = new JapaneseLanguageProcessor();

    @Test
    void testTokenizationAndReading() {
        LyricLine line = processor.processLine("桜の花びらが風に舞う");

        List<Token> tokens = line.getTokens();
        assertEquals(7, tokens.size());
        assertEquals("桜", tokens.get(0).getText());
        assertEquals("の", tokens.get(1).getText());
        assertEquals("花びら", tokens.get(2).getText());
        assertEquals("舞う", tokens.get(6).getText());

        // 读音格式：振假名 + 空格 + 罗马字
        assertEquals("さくら sakura", tokens.get(0).getPronunciation());
        assertEquals("はなびら hanabira", tokens.get(2).getPronunciation());
        assertEquals("まう mau", tokens.get(6).getPronunciation());
    }

    @Test
    void testPartOfSpeech() {
        List<Token> tokens = processor.processLine("桜の花びらが風に舞う").getTokens();

        assertEquals("名詞", tokens.get(0).getPartOfSpeech());
        assertEquals("助詞", tokens.get(1).getPartOfSpeech());
        assertEquals("動詞", tokens.get(6).getPartOfSpeech());
    }

    @Test
    void testParticleHaReadsWa() {
        LyricLine line = processor.processLine("これは日本語の歌です。");
        Token ha = line.getTokens().get(1);

        assertEquals("は", ha.getText());
        assertEquals("は wa", ha.getPronunciation());
        assertTrue(ha.hasFlag(JapaneseLanguageProcessor.FLAG_SPECIAL_READING));
    }

    @Test
    void testKanjiWordIsDifficult() {
        List<Token> tokens = processor.processLine("桜の花びらが風に舞う").getTokens();

        assertTrue(tokens.get(0).isDifficult());
        assertTrue(tokens.get(0).hasFlag(JapaneseLanguageProcessor.FLAG_KANJI));
        assertFalse(tokens.get(1).isDifficult());
    }

    @Test
    void testLoanwordIsMarked() {
        List<Token> tokens = processor.processLine("コンピューターの画面").getTokens();
        Token loanword = tokens.get(0);

        assertEquals("コンピューター", loanword.getText());
        assertEquals("こんぴゅーたー kompyuutaa", loanword.getPronunciation());
        assertTrue(loanword.hasFlag(JapaneseLanguageProcessor.FLAG_LOANWORD));
        assertTrue(loanword.isDifficult());
    }

    @Test
    void testSokuonAcrossTokensIsMerged() {
        List<Token> tokens = processor.processLine("まっちゃを飲んだ").getTokens();

        // Kuromoji 会切成「まっ」+「ちゃ」，插件需合并回一个词才能得到 matcha
        assertEquals("まっちゃ", tokens.get(0).getText());
        assertEquals("まっちゃ matcha", tokens.get(0).getPronunciation());
    }

    @Test
    void testPunctuationHasNoPronunciation() {
        LyricLine line = processor.processLine("これは歌です。");
        Token last = line.getTokens().get(line.getTokens().size() - 1);

        assertEquals("。", last.getText());
        assertEquals("", last.getPronunciation());
        assertEquals("記号", last.getPartOfSpeech());
        assertTrue(last.hasFlag(JapaneseLanguageProcessor.FLAG_PUNCTUATION));
    }

    @Test
    void testOffsetsPointBackToOriginalText() {
        String lyric = "君の声が遠く聞こえる";
        List<Token> tokens = processor.processLine(lyric).getTokens();

        for (Token token : tokens) {
            assertTrue(token.getStart() >= 0);
            assertTrue(token.getEnd() > token.getStart());
            assertEquals(token.getText(), lyric.substring(token.getStart(), token.getEnd()));
        }
    }

    @Test
    void testSingUnitsCoverWholeLine() {
        String lyric = "桜の花びらが風に舞う";
        LyricLine line = processor.processLine(lyric);
        List<SingUnit> units = line.getSingUnits();

        assertFalse(units.isEmpty());

        int totalMoras = line.getTokens().stream()
                .mapToInt(token -> JapaneseMoraCounter.countPronunciation(token.getPronunciation()))
                .sum();

        StringBuilder rebuilt = new StringBuilder();
        int unitMoras = 0;
        for (int i = 0; i < units.size(); i++) {
            SingUnit unit = units.get(i);
            assertEquals(i + 1, unit.getUnitNumber());
            assertTrue(unit.getSyllableCount() > 0);
            assertTrue(unit.getSyllableCount() <= 16, "单元不应超过 16 个音拍：" + unit.getText());
            rebuilt.append(unit.getText());
            unitMoras += unit.getSyllableCount();
        }

        assertEquals(lyric, rebuilt.toString());
        assertEquals(totalMoras, unitMoras);
    }

    @Test
    void testLongLineIsSplitIntoSeveralUnits() {
        String lyric = "君の声が遠く聞こえる桜の花びらが風に舞う";
        List<SingUnit> units = processor.processLine(lyric).getSingUnits();

        assertTrue(units.size() >= 2, "21 个音拍应当切成多个演唱单元");
        for (SingUnit unit : units) {
            assertTrue(unit.getSyllableCount() <= 16);
        }
        assertEquals(lyric,
                units.stream().map(SingUnit::getText).reduce("", String::concat));
    }

    @Test
    void testSplitIntoSingUnitsIsExposed() {
        LyricLine line = processor.processLine("桜の花びらが風に舞う");
        List<SingUnit> fromTokens = processor.splitIntoSingUnits(line.getTokens());

        assertEquals(line.getSingUnits().size(), fromTokens.size());
        assertEquals(line.getSingUnits().get(0).getText(), fromTokens.get(0).getText());
    }

    @Test
    void testEmptyInput() {
        LyricLine line = processor.processLine("");
        assertNotNull(line.getTokens());
        assertTrue(line.getTokens().isEmpty());
        assertTrue(line.getSingUnits().isEmpty());

        LyricLine nullLine = processor.processLine(null);
        assertTrue(nullLine.getTokens().isEmpty());
    }

    @Test
    void testLanguageCode() {
        assertEquals("ja", processor.getLanguageCode());
    }
}