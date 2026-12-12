
package org.example.lyric.model;

import java.util.List;

public class LyricLine {

    // 歌词行编号
    private int lineNumber;

    // 原文
    private String originalText;

    // 逐词分析结果
    private List<Token> tokens;

    // 演唱单元
    private List<SingUnit> singUnits;

    // 整行译文
    private String translation;

    public LyricLine() {
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public void setLineNumber(int lineNumber) {
        this.lineNumber = lineNumber;
    }

    public String getOriginalText() {
        return originalText;
    }

    public void setOriginalText(String originalText) {
        this.originalText = originalText;
    }

    public List<Token> getTokens() {
        return tokens;
    }

    public void setTokens(List<Token> tokens) {
        this.tokens = tokens;
    }

    public List<SingUnit> getSingUnits() {
        return singUnits;
    }

    public void setSingUnits(List<SingUnit> singUnits) {
        this.singUnits = singUnits;
    }

    public String getTranslation() {
        return translation;
    }

    public void setTranslation(String translation) {
        this.translation = translation;
    }
}
