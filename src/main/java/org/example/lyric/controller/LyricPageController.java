package org.example.lyric.controller;

import org.example.lyric.core.PipelineOrchestrator;
import org.example.lyric.model.SongDocument;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 页面控制器，专门给Thymeleaf网页使用，返回页面，不是JSON
 */
@Controller
public class LyricPageController {

    private final PipelineOrchestrator pipelineOrchestrator;

    @Autowired
    public LyricPageController(PipelineOrchestrator pipelineOrchestrator) {
        this.pipelineOrchestrator = pipelineOrchestrator;
    }

    // GET访问打开输入表单页面
    @GetMapping("/")
    public String indexPage() {
        return "index";
    }

    // 提交表单 → 单句预览（图一界面）
    @PostMapping("/parse-preview")
    public String parsePreview(
            @RequestParam String inputLyrics,
            @RequestParam(required = false) String selectLang,
            Model model
    ) {
        SongDocument doc = pipelineOrchestrator.process(inputLyrics, selectLang);
        model.addAttribute("doc", doc);
        model.addAttribute("printMode", false);
        return "index";
    }

    // 提交表单 → 全文打印页面（图二界面，适合Ctrl+P打印）
    @PostMapping("/parse-print")
    public String parsePrint(
            @RequestParam String inputLyrics,
            @RequestParam(required = false) String selectLang,
            Model model
    ) {
        SongDocument doc = pipelineOrchestrator.process(inputLyrics, selectLang);
        model.addAttribute("doc", doc);
        model.addAttribute("printMode", true);
        return "fullResult";
    }
}
