
package org.example.lyric.korean;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KoreanSoundChangeTest {

    private final KoreanSoundChange soundChange = new KoreanSoundChange();

    @Test
    void testLiaison() {
        assertEquals("구거", soundChange.applyLiaison("국어"));
    }

    @Test
    void testNasalization() {
        assertEquals("궁민", soundChange.applyNasalization("국민"));
    }

    @Test
    void testTensification() {
        assertEquals("학꾜", soundChange.applyTensification("학교"));
    }

    @Test
    void testAspiration() {
        assertEquals("조타", soundChange.applyAspiration("좋다"));
    }
    @Test
    void testHieutDeletion() {
        assertEquals("조아", soundChange.applyHieutDeletion("좋아"));
        assertEquals("노아", soundChange.applyHieutDeletion("놓아"));
    }
}
