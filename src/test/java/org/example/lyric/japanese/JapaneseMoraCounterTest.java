package org.example.lyric.japanese;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JapaneseMoraCounterTest {

    @Test
    void testSimpleKana() {
        assertEquals(3, JapaneseMoraCounter.count("さくら"));
        assertEquals(2, JapaneseMoraCounter.count("かぜ"));
    }

    @Test
    void testYouonCountsAsOneMora() {
        // きょう = きょ + う = 2 拍，小写 ょ 不单独成拍
        assertEquals(2, JapaneseMoraCounter.count("きょう"));
        assertEquals(2, JapaneseMoraCounter.count("しゃしん".substring(0, 3)));
    }

    @Test
    void testSokuonAndHatsuonCount() {
        assertEquals(3, JapaneseMoraCounter.count("ずっと"));
        assertEquals(4, JapaneseMoraCounter.count("しんぶん"));
    }

    @Test
    void testLongVowelMarkCounts() {
        assertEquals(4, JapaneseMoraCounter.count("こーひー"));
        assertEquals(6, JapaneseMoraCounter.count("こんぴゅーたー"));
    }

    @Test
    void testPunctuationAndEmpty() {
        assertEquals(0, JapaneseMoraCounter.count("。"));
        assertEquals(0, JapaneseMoraCounter.count(""));
        assertEquals(0, JapaneseMoraCounter.count(null));
    }

    @Test
    void testCountPronunciationExtractsKanaPart() {
        assertEquals(2, JapaneseMoraCounter.countPronunciation("きょう kyou"));
        assertEquals(3, JapaneseMoraCounter.countPronunciation("さくら"));
        assertEquals(0, JapaneseMoraCounter.countPronunciation(""));
        assertEquals(0, JapaneseMoraCounter.countPronunciation(null));
    }
}