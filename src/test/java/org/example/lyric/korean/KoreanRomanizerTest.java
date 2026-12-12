
package org.example.lyric.korean;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KoreanRomanizerTest {

    private final KoreanRomanizer romanizer = new KoreanRomanizer();

    @Test
    void testKoreanWord() {
        assertEquals("hanguk", romanizer.romanize("한국"));
    }

    @Test
    void testLove() {
        assertEquals("sarang", romanizer.romanize("사랑"));
    }

    @Test
    void testEmptyText() {
        assertEquals("", romanizer.romanize(""));
    }

    @Test
    void testMixedText() {
        assertEquals("hello hanguk!", romanizer.romanize("hello 한국!"));
    }
}
