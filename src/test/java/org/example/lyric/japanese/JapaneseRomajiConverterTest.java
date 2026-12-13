package org.example.lyric.japanese;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JapaneseRomajiConverterTest {

    private final JapaneseRomajiConverter converter = new JapaneseRomajiConverter();

    @Test
    void testBasicHiragana() {
        assertEquals("sakura", converter.toRomaji("さくら"));
        assertEquals("kaze", converter.toRomaji("かぜ"));
        assertEquals("nihongo", converter.toRomaji("にほんご"));
    }

    @Test
    void testYouonIsMatchedAsOneUnit() {
        assertEquals("kyou", converter.toRomaji("きょう"));
        assertEquals("shashin", converter.toRomaji("しゃしん"));
        assertEquals("chuugoku", converter.toRomaji("ちゅうごく"));
        assertEquals("ja", converter.toRomaji("じゃ"));
    }

    @Test
    void testSokuonDoublesConsonant() {
        assertEquals("zutto", converter.toRomaji("ずっと"));
        assertEquals("gakkou", converter.toRomaji("がっこう"));
        assertEquals("kitto", converter.toRomaji("きっと"));
    }

    @Test
    void testSokuonBeforeChaAndSha() {
        // まっちゃ → matcha，けっしん → kesshin
        assertEquals("matcha", converter.toRomaji("まっちゃ"));
        assertEquals("kesshin", converter.toRomaji("けっしん"));
    }

    @Test
    void testHatsuon() {
        assertEquals("shimbun", converter.toRomaji("しんぶん"));
        assertEquals("kampai", converter.toRomaji("かんぱい"));
        assertEquals("n", converter.toRomaji("ん"));
    }

    @Test
    void testHatsuonBeforeVowelOrY() {
        assertEquals("shin'you", converter.toRomaji("しんよう"));
        assertEquals("gen'in", converter.toRomaji("げんいん"));
    }

    @Test
    void testLongVowelMarkRepeatsPreviousVowel() {
        assertEquals("koohii", converter.toRomaji("こーひー"));
        assertEquals("kompyuutaa", converter.toRomaji("こんぴゅーたー"));
    }

    @Test
    void testOuAndEiAreKept() {
        // 长音默认保留假名逐字转写，便于学习者按假名念
        assertEquals("toukyou", converter.toRomaji("とうきょう"));
        assertEquals("sensei", converter.toRomaji("せんせい"));
    }

    @Test
    void testKatakanaInputIsAccepted() {
        assertEquals("koohii", converter.toRomaji("コーヒー"));
        assertEquals("sakura", converter.toRomaji("サクラ"));
    }

    @Test
    void testParticleReadings() {
        assertEquals("wa", converter.toRomaji("は", "は", "助詞"));
        assertEquals("e", converter.toRomaji("へ", "へ", "助詞"));
        assertEquals("o", converter.toRomaji("を", "を", "助詞"));
    }

    @Test
    void testParticleReadingOnlyAppliesToParticles() {
        // 同じ「は」在名词里仍然读 ha（例：葉）
        assertEquals("ha", converter.toRomaji("は", "は", "名詞"));
    }

    @Test
    void testPunctuationAndEmpty() {
        assertEquals("", converter.toRomaji("。"));
        assertEquals("", converter.toRomaji("、"));
        assertEquals("", converter.toRomaji(""));
        assertEquals("", converter.toRomaji(null));
    }
}