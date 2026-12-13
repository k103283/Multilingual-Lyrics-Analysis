
package org.example.lyric.english;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArpabetToIpaTest {

    private final ArpabetToIpa converter = new ArpabetToIpa();

    @Test
    void testSingleWordTranscription() {
        assertEquals("həˈloʊ",
                converter.toIpa(List.of("HH", "AH0", "L", "OW1")));
        assertEquals("kəmˈpjuːtɚ",
                converter.toIpa(List.of("K", "AH0", "M", "P", "Y", "UW1", "T", "ER0")));
        assertEquals("lʌv",
                converter.toIpa(List.of("L", "AH1", "V")));
        assertEquals("wɜːrld",
                converter.toIpa(List.of("W", "ER1", "L", "D")));
        assertEquals("θɪŋk",
                converter.toIpa(List.of("TH", "IH1", "NG", "K")));
        assertEquals("deɪ",
                converter.toIpa(List.of("D", "EY1")));
    }

    @Test
    void testPrimaryAndSecondaryStressPlacement() {
        // understand：AH2 N D ER0 S T AE1 N D
        assertEquals("ˌʌndɚˈstænd", converter.toIpa(
                List.of("AH2", "N", "D", "ER0", "S", "T", "AE1", "N", "D")));
        assertEquals("fɚˈevɚ",
                converter.toIpa(List.of("F", "ER0", "EH1", "V", "ER0")));
    }

    @Test
    void testSingleSyllableHasNoStressMark() {
        String ipa = converter.toIpa(List.of("D", "OW1", "N", "T"));
        assertFalse(ipa.contains("ˈ"), "单音节词不标重音");
        assertEquals("doʊnt", ipa);
    }

    @Test
    void testEmptyAndConsonantOnlyInput() {
        assertEquals("", converter.toIpa(List.of()));
        assertEquals("hm", converter.toIpa(List.of("HH", "M")));
    }

    @Test
    void testVowelStressAllophones() {
        assertTrue(converter.toIpa(List.of("AH0")).contains("ə"));
        assertTrue(converter.toIpa(List.of("AH1")).contains("ʌ"));
        assertEquals("ɚ", converter.toIpa(List.of("ER0")));
        assertEquals("ɜːr", converter.toIpa(List.of("ER1")));
    }
}
