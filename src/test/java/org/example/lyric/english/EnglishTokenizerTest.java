package org.example.lyric.english;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnglishTokenizerTest {

    private final EnglishTokenizer tokenizer = new EnglishTokenizer();

    @Test
    void testWordsKeepApostrophes() {
        List<EnglishTokenizer.EnglishTokenSpan> tokens =
                tokenizer.tokenize("I don't wanna go");

        assertEquals(4, tokens.size());
        assertEquals("don't", tokens.get(1).text());
        assertFalse(tokens.get(1).punctuation());
    }

    @Test
    void testLeadingApostropheWordIsNotPunctuation() {
        List<EnglishTokenizer.EnglishTokenSpan> tokens =
                tokenizer.tokenize("'cause I love you");

        assertEquals("'cause", tokens.get(0).text());
        assertFalse(tokens.get(0).punctuation());
        assertTrue(tokens.get(0).isWord());
    }

    @Test
    void testHyphenatedWordStaysTogether() {
        List<EnglishTokenizer.EnglishTokenSpan> tokens =
                tokenizer.tokenize("a close-up view");

        assertEquals("close-up", tokens.get(1).text());
        assertFalse(tokens.get(1).punctuation());
    }

    @Test
    void testPunctuationAndNumbers() {
        List<EnglishTokenizer.EnglishTokenSpan> tokens =
                tokenizer.tokenize("Track 24, ready!");

        assertEquals("24", tokens.get(1).text());
        assertTrue(tokens.get(1).number());
        assertEquals(",", tokens.get(2).text());
        assertTrue(tokens.get(2).punctuation());
        assertEquals("!", tokens.get(4).text());
    }

    @Test
    void testOffsetsMatchOriginalText() {
        String line = "Hello, world! I don't know.";
        for (EnglishTokenizer.EnglishTokenSpan token : tokenizer.tokenize(line)) {
            assertEquals(token.text(), line.substring(token.start(), token.end()));
        }
    }

    @Test
    void testBlankLineYieldsNoTokens() {
        assertTrue(tokenizer.tokenize("   ").isEmpty());
        assertTrue(tokenizer.tokenize(null).isEmpty());
    }
}
