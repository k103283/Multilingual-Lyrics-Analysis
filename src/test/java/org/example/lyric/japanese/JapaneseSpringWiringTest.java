package org.example.lyric.japanese;

import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.core.ProcessorRegistry;
import org.example.lyric.model.SongDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 Spring 容器能自动注册日语插件，并与英、韩插件共存。
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.translation.enabled=false"})
class JapaneseSpringWiringTest {

    @Autowired
    private PipelineOrchestrator orchestrator;

    @Autowired
    private ProcessorRegistry processorRegistry;

    @Test
    void testJapanesePluginIsRegistered() {
        assertTrue(processorRegistry.contains("ja"));
        assertTrue(processorRegistry.contains("ko"));
        assertTrue(processorRegistry.contains("en"));
        assertEquals("ja", processorRegistry.getProcessor("ja").getLanguageCode());
    }

    @Test
    void testJapaneseRequestThroughSpringContext() {
        SongDocument document = orchestrator.process("桜の花びらが風に舞う", "ja");

        assertEquals("ja", document.getLanguageCode());
        assertEquals(1, document.getLines().size());
        assertEquals("さくら sakura",
                document.getLines().get(0).getTokens().get(0).getPronunciation());
        assertFalse(document.getLines().get(0).getSingUnits().isEmpty());
    }
}