package org.example.lyric.core;

import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 通用演唱单元切分器测试（组员 B）。
 *
 * <p>为了让测试不依赖任何具体语言，这里用「字符数即音节数」的假 Token：
 * 一个「ああ」= 2 个音节，标点用词性 PUNCT 表示。</p>
 */
class SingUnitSplitterTest {

    /** 音拍数 = 文本长度，便于精确构造阈值场景 */
    private static final ToIntFunction<Token> LENGTH_COUNTER = token -> token.getText().length();

    private static final java.util.function.Predicate<Token> PUNCT =
            token -> "PUNCT".equals(token.getPartOfSpeech());

    @Test
    void testShortLineStaysInOneUnit() {
        SingUnitSplitter splitter = SingUnitSplitter.forJapanese(LENGTH_COUNTER, PUNCT);
        List<SingUnit> units = splitter.split(words("ああ", 6));

        assertEquals(1, units.size());
        assertEquals(12, units.get(0).getSyllableCount());
        assertEquals(1, units.get(0).getUnitNumber());
    }

    @Test
    void testLongLineIsSplitWithinMax() {
        SingUnitSplitter splitter = new SingUnitSplitter(12, 16, java.util.Set.of(), LENGTH_COUNTER, PUNCT, false);
        List<SingUnit> units = splitter.split(words("ああ", 10)); // 20 个音节

        assertEquals(2, units.size());
        assertEquals(12, units.get(0).getSyllableCount());
        assertEquals(8, units.get(1).getSyllableCount());
        units.forEach(unit -> assertTrue(unit.getSyllableCount() <= 16));
    }

    @Test
    void testCutPrefersBreakWord() {
        SingUnitSplitter splitter = SingUnitSplitter.forJapanese(LENGTH_COUNTER, PUNCT);

        List<Token> tokens = new ArrayList<>(words("ああ", 6)); // 12 个音节
        tokens.add(token("は", "助詞"));                        // 累计 13
        tokens.addAll(words("ああ", 4));                        // 8 个音节

        List<SingUnit> units = splitter.split(tokens);

        assertEquals(2, units.size());
        assertTrue(units.get(0).getText().endsWith("は"),
                "应当在助词「は」之后换气，实际：" + units.get(0).getText());
        assertEquals(13, units.get(0).getSyllableCount());
        assertEquals(8, units.get(1).getSyllableCount());
    }

    @Test
    void testTooShortFragmentIsMergedBack() {
        // 尾部只剩 6 个音节，低于 8 的碎片阈值，应合并回前一单元
        SingUnitSplitter splitter = new SingUnitSplitter(
                12, 16, 8, java.util.Set.of(), LENGTH_COUNTER, PUNCT, false);

        List<SingUnit> units = splitter.split(words("ああ", 9)); // 18 个音节

        assertEquals(1, units.size());
        assertEquals(18, units.get(0).getSyllableCount());
    }

    @Test
    void testPunctuationSplitsSegments() {
        SingUnitSplitter splitter = SingUnitSplitter.forJapanese(LENGTH_COUNTER, PUNCT);

        List<Token> tokens = new ArrayList<>(words("ああ", 2));
        tokens.add(token("、", "PUNCT"));
        tokens.addAll(words("ああ", 2));

        List<SingUnit> units = splitter.split(tokens);

        assertEquals(2, units.size());
        assertEquals("ああああ、", units.get(0).getText());
        assertEquals("ああああ", units.get(1).getText());
    }

    @Test
    void testSpaceSeparatedJoinerForEnglish() {
        SingUnitSplitter splitter = SingUnitSplitter.forEnglish(LENGTH_COUNTER, PUNCT);

        List<Token> tokens = List.of(token("hello", "NN"), token("world", "NN"));
        List<SingUnit> units = splitter.split(tokens);

        assertEquals(1, units.size());
        assertEquals("hello world", units.get(0).getText());
        assertEquals(10, units.get(0).getSyllableCount());
    }

    @Test
    void testKoreanConfigurationIsTenToFourteen() {
        // 韩语配置同样复用本算法：10 至 14 个音节
        SingUnitSplitter splitter = SingUnitSplitter.forKorean(LENGTH_COUNTER, PUNCT);
        List<SingUnit> units = splitter.split(words("가가가", 6)); // 18 个音节

        assertEquals(2, units.size());
        assertEquals(12, units.get(0).getSyllableCount());
        units.forEach(unit -> assertTrue(unit.getSyllableCount() <= 14));
    }

    @Test
    void testDifficultFlagPropagates() {
        SingUnitSplitter splitter = SingUnitSplitter.forJapanese(LENGTH_COUNTER, PUNCT);

        Token easy = token("ああ", "名詞");
        Token hard = token("ああ", "名詞");
        hard.setDifficult(true);

        List<SingUnit> units = splitter.split(List.of(easy, hard));

        assertTrue(units.get(0).isDifficult());
    }

    @Test
    void testEmptyAndNull() {
        SingUnitSplitter splitter = SingUnitSplitter.forJapanese(LENGTH_COUNTER, PUNCT);

        assertTrue(splitter.split(new ArrayList<>()).isEmpty());
        assertTrue(splitter.split(null).isEmpty());
    }

    @Test
    void testInvalidThresholdIsRejected() {
        boolean thrown = false;
        try {
            new SingUnitSplitter(16, 12, java.util.Set.of(), LENGTH_COUNTER, PUNCT, false);
        } catch (IllegalArgumentException e) {
            thrown = true;
        }
        assertTrue(thrown);
    }

    private static List<Token> words(String text, int count) {
        List<Token> tokens = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            tokens.add(token(text, "名詞"));
        }
        return tokens;
    }

    private static Token token(String text, String partOfSpeech) {
        Token token = new Token();
        token.setText(text);
        token.setPartOfSpeech(partOfSpeech);
        token.setPronunciation(text);
        return token;
    }
}