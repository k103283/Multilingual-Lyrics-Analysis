
package org.example.lyric.demo;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DemoLanguageProcessorTest {

    private final DemoLanguageProcessor processor =
            new DemoLanguageProcessor();

    @Test
    void shouldReturnDemoLanguageCode() {
        assertEquals("demo", processor.getLanguageCode());
    }

    @Test
    void shouldProcessLyricLine() {
        LyricLine line = processor.processLine("Hello world");

        assertEquals("Hello world", line.getOriginalText());
        assertEquals(1, line.getTokens().size());
        assertEquals("Hello world", line.getTokens().get(0).getText());
    }

    @Test
    void shouldSplitTokensIntoSingUnits() {
        Token token = new Token();
        token.setText("Hello");

        List<SingUnit> units =
                processor.splitIntoSingUnits(List.of(token));

        assertEquals(1, units.size());
        assertEquals("Hello", units.get(0).getText());
    }
}
