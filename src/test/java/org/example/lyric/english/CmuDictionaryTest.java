
package org.example.lyric.english;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CmuDictionaryTest {

    private static final String SAMPLE_DICT = """
            ;;; test dictionary
            hello HH AH0 L OW1
            read R EH1 D
            read(2) R IY1 D
            love L AH1 V
            don't D OW1 N T
            """;

    private CmuDictionary dictionary() {
        return new CmuDictionary(new ByteArrayInputStream(
                SAMPLE_DICT.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void testLookupIsCaseInsensitiveAndIgnoresPunctuation() {
        CmuDictionary dictionary = dictionary();
        assertEquals(List.of("HH", "AH0", "L", "OW1"), dictionary.lookup("Hello") .get(0));
        assertEquals(List.of("HH", "AH0", "L", "OW1"), dictionary.lookup("hello,").get(0));
    }

    @Test
    void testAlternatePronunciationsAreMerged() {
        CmuDictionary dictionary = dictionary();
        List<List<String>> read = dictionary.lookup("read");
        assertEquals(2, read.size());
        assertEquals(List.of("R", "EH1", "D"), read.get(0));
        assertEquals(List.of("R", "IY1", "D"), read.get(1));
    }

    @Test
    void testUnknownWordReturnsEmpty() {
        assertTrue(dictionary().lookup("zephyra").isEmpty());
        assertTrue(dictionary().contains("hello"));
    }

    @Test
    void testApostropheAndCommentHandling() {
        CmuDictionary dictionary = dictionary();
        assertEquals(List.of("D", "OW1", "N", "T"),
                dictionary.lookup("don't").get(0));
        assertTrue(dictionary.size() >= 5);
    }

    @Test
    void testSharedDictionaryLoadsBundledResource() {
        CmuDictionary shared = CmuDictionary.shared();
        assertTrue(shared.size() > 100_000, "应加载完整的 CMU 词典");
        assertEquals(List.of("HH", "AH0", "L", "OW1"),
                shared.lookup("hello").get(0));
    }
}
