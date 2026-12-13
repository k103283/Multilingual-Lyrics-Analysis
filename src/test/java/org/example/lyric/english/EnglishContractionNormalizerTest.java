
package org.example.lyric.english;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnglishContractionNormalizerTest {

    private final EnglishContractionNormalizer normalizer =
            new EnglishContractionNormalizer();

    @Test
    void testCommonContractionsExpandToDictionaryForms() {
        assertEquals("do not", normalizer.expansionOf("don't").orElseThrow());
        assertEquals("cannot", normalizer.expansionOf("can't").orElseThrow());
        assertEquals("will not", normalizer.expansionOf("won't").orElseThrow());
        assertEquals("is not", normalizer.expansionOf("ain't").orElseThrow());
        assertEquals("let us", normalizer.expansionOf("let's").orElseThrow());
    }

    @Test
    void testSlangAndElisionForms() {
        assertEquals("going to", normalizer.expansionOf("gonna").orElseThrow());
        assertEquals("want to", normalizer.expansionOf("wanna").orElseThrow());
        assertEquals("kind of", normalizer.expansionOf("kinda").orElseThrow());
        assertEquals("because", normalizer.expansionOf("'cause").orElseThrow());
        assertEquals("them", normalizer.expansionOf("'em").orElseThrow());
        assertEquals("you all", normalizer.expansionOf("y'all").orElseThrow());
        assertEquals("nothing", normalizer.expansionOf("nothin'").orElseThrow());
    }

    @Test
    void testSuffixRulesCoverUnlistedContractions() {
        assertEquals("could not", normalizer.expansionOf("couldn't").orElseThrow());
        assertEquals("she will", normalizer.expansionOf("she'll").orElseThrow());
        assertEquals("we are", normalizer.expansionOf("we're").orElseThrow());
        assertEquals("they have", normalizer.expansionOf("they've").orElseThrow());
        assertEquals("i would", normalizer.expansionOf("i'd").orElseThrow());
        assertEquals("loving", normalizer.expansionOf("lovin'").orElseThrow());
    }

    @Test
    void testCurlyApostropheIsNormalized() {
        assertEquals("do not", normalizer.expansionOf("don\u2019t").orElseThrow());
        assertTrue(normalizer.isContraction("don\u2019t"));
    }

    @Test
    void testPlainWordIsNotAContraction() {
        assertTrue(normalizer.expansionOf("hello").isEmpty());
        assertFalse(normalizer.isContraction("hello"));
        assertFalse(normalizer.isContraction("o'clock"));
    }
}
