package org.example.lyric.japanese;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JapaneseKanaConverterTest {

    private final JapaneseKanaConverter converter = new JapaneseKanaConverter();

    @Test
    void testKatakanaToHiragana() {
        assertEquals("さくら", converter.toHiragana("サクラ"));
        assertEquals("にほんご", converter.toHiragana("ニホンゴ"));
    }

    @Test
    void testLongVowelMarkIsKept() {
        assertEquals("こーひー", converter.toHiragana("コーヒー"));
        assertEquals("こんぴゅーたー", converter.toHiragana("コンピューター"));
    }

    @Test
    void testVuIsConverted() {
        assertEquals("ゔぁいおりん", converter.toHiragana("ヴァイオリン"));
    }

    @Test
    void testNonKatakanaIsKept() {
        assertEquals("桜の花、", converter.toHiragana("桜の花、"));
        assertEquals("", converter.toHiragana(null));
    }

    @Test
    void testHiraganaToKatakana() {
        assertEquals("サクラ", converter.toKatakana("さくら"));
        assertEquals("", converter.toKatakana(null));
    }

    @Test
    void testScriptDetection() {
        assertTrue(converter.containsKanji("桜"));
        assertFalse(converter.containsKanji("さくら"));
        assertTrue(converter.containsKatakana("コンピューター"));
        assertFalse(converter.containsKatakana("さくら"));
        assertTrue(converter.containsKana("さくら"));
        assertFalse(converter.containsKana("、。"));
        assertFalse(converter.containsKana(null));
    }
}