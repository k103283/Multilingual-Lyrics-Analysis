
package org.example.lyric.model;

import java.util.List;

public class SingUnit {

    // 演唱单元编号
    private int unitNumber;

    // 演唱单元原文
    private String text;

    // 对应的词语
    private List<Token> tokens;

    // 音节数量
    private int syllableCount;

    // 是否需要特别注意
    private boolean difficult;

    public SingUnit() {
    }

    public int getUnitNumber() {
        return unitNumber;
    }

    public void setUnitNumber(int unitNumber) {
        this.unitNumber = unitNumber;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public List<Token> getTokens() {
        return tokens;
    }

    public void setTokens(List<Token> tokens) {
        this.tokens = tokens;
    }

    public int getSyllableCount() {
        return syllableCount;
    }

    public void setSyllableCount(int syllableCount) {
        this.syllableCount = syllableCount;
    }

    public boolean isDifficult() {
        return difficult;
    }

    public void setDifficult(boolean difficult) {
        this.difficult = difficult;
    }
}
