
package org.example.lyric.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SongDocument {

    // 任务编号
    private String taskId;

    // 歌词原文
    private String originalLyrics;

    // 歌词语种
    private String languageCode;

    // 歌词行集合
    private List<LyricLine> lines;

    // 生词集合
    private List<String> vocabulary;

    // 处理时间
    private LocalDateTime createdAt;

    // 处理过程中的警告（翻译降级、清洗提示等），供界面提示用户
    private List<String> warnings = new ArrayList<>();

    public SongDocument() {
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getOriginalLyrics() {
        return originalLyrics;
    }

    public void setOriginalLyrics(String originalLyrics) {
        this.originalLyrics = originalLyrics;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public List<LyricLine> getLines() {
        return lines;
    }

    public void setLines(List<LyricLine> lines) {
        this.lines = lines;
    }

    public List<String> getVocabulary() {
        return vocabulary;
    }

    public void setVocabulary(List<String> vocabulary) {
        this.vocabulary = vocabulary;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings == null ? new ArrayList<>() : warnings;
    }
}
