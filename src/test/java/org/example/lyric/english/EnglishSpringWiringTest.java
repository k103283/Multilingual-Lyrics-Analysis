package org.example.lyric.english;

import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.model.SongDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 Spring 容器能同时装配英、韩、示例三个插件与翻译服务。
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.translation.enabled=false"})
class EnglishSpringWiringTest {

    @Autowired
    private PipelineOrchestrator orchestrator;

    @Test
    void testEnglishRequestThroughSpringContext() {
        SongDocument document = orchestrator.process(
                "Hello, world\nI don't wanna live forever", "en");

        assertEquals("en", document.getLanguageCode());
        assertEquals(2, document.getLines().size());
        assertEquals("həˈloʊ",
                document.getLines().get(0).getTokens().get(0).getPronunciation());
        assertFalse(document.getLines().get(0).getSingUnits().isEmpty());
        assertTrue(document.getWarnings().stream()
                .anyMatch(warning -> warning.contains("翻译功能未启用")));
    }
}
