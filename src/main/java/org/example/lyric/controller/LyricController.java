package org.example.lyric.controller;

import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.model.SongDocument;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lyrics")
public class LyricController {

    private final PipelineOrchestrator orchestrator;

    public LyricController(PipelineOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/process")
    public SongDocument process(
            @RequestParam String lyrics,
            @RequestParam(required = false) String language) {
        return orchestrator.process(lyrics, language);
    }
}