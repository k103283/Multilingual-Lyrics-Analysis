
package org.example.lyric.korean;

import org.example.lyric.core.LyricCleaner;
import org.example.lyric.core.LanguageDetector;
import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.core.ProcessorRegistry;
import org.example.lyric.model.SongDocument;
import org.example.lyric.processor.LanguageProcessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KoreanPipelineTest {

    @Test
    void testKoreanPipeline() {
        KoreanLanguageProcessor koreanProcessor =
                new KoreanLanguageProcessor();

        List<LanguageProcessor> processors =
                List.of(koreanProcessor);

        ProcessorRegistry registry =
                new ProcessorRegistry(processors);

        PipelineOrchestrator orchestrator =
                new PipelineOrchestrator(
                        new LyricCleaner(),
                        new LanguageDetector(),
                        registry
                );

        SongDocument document =
                orchestrator.process("안녕하세요\n사랑해요", "ko");

        assertNotNull(document);
        assertEquals("ko", document.getLanguageCode());
        assertEquals(2, document.getLines().size());
        assertFalse(document.getTaskId().isEmpty());
    }
}
