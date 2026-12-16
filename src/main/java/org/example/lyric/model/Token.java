
package org.example.lyric.model;

import java.util.ArrayList;
import java.util.List;

public class Token {

    // 词语或语言单位
    private String text;

    // 词典原形（动词/形容词等的基本形；无原形时与 text 相同）
    private String lemma;

    // 词性
    private String partOfSpeech;

    // 读音
    private String pronunciation;

    // 中文释义
    private String meaning;

    // 是否为疑难词
    private boolean difficult;

    // 词语在本行原文中的起止下标（从 0 开始，不含 end；未知时为 -1）
    private int start = -1;

    private int end = -1;

    // 附加标记，例如：缩写、OOV、多音、数字、专名
    private List<String> flags = new ArrayList<>();

    public Token() {
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getLemma() {
        return lemma;
    }

    public void setLemma(String lemma) {
        this.lemma = lemma;
    }

    public String getPartOfSpeech() {
        return partOfSpeech;
    }

    public void setPartOfSpeech(String partOfSpeech) {
        this.partOfSpeech = partOfSpeech;
    }

    public String getPronunciation() {
        return pronunciation;
    }

    public void setPronunciation(String pronunciation) {
        this.pronunciation = pronunciation;
    }

    public String getMeaning() {
        return meaning;
    }

    public void setMeaning(String meaning) {
        this.meaning = meaning;
    }

    public boolean isDifficult() {
        return difficult;
    }

    public void setDifficult(boolean difficult) {
        this.difficult = difficult;
    }

    public int getStart() {
        return start;
    }

    public void setStart(int start) {
        this.start = start;
    }

    public int getEnd() {
        return end;
    }

    public void setEnd(int end) {
        this.end = end;
    }

    public List<String> getFlags() {
        return flags;
    }

    public void setFlags(List<String> flags) {
        this.flags = flags == null ? new ArrayList<>() : flags;
    }

    // 追加一个标记，重复标记不会重复写入
    public void addFlag(String flag) {
        if (flag == null || flag.isBlank()) {
            return;
        }
        if (this.flags == null) {
            this.flags = new ArrayList<>();
        }
        if (!this.flags.contains(flag)) {
            this.flags.add(flag);
        }
    }

    // 判断是否带有某个标记
    public boolean hasFlag(String flag) {
        return this.flags != null && this.flags.contains(flag);
    }
}
