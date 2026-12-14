package org.example.lyric.japanese;

/**
 * 片假名与平假名互转。
 *
 * <p>片假名与平假名在 Unicode 中同段排列，偏移固定为 0x60
 * （ァ U+30A1 → ぁ U+3041），逐字符做码位平移即可，长音符「ー」U+30FC
 * 不属于该区间，保持原样。</p>
 */
public class JapaneseKanaConverter {

    /** 片假名区间起点：ァ */
    private static final char KATAKANA_START = '\u30A1';

    /** 片假名区间终点：ヶ */
    private static final char KATAKANA_END = '\u30F6';

    /** 片假名与平假名的码位差 */
    private static final int KANA_OFFSET = 0x60;

    /**
     * 片假名转平假名；非片假名字符（汉字、长音符、标点）原样保留。
     */
    public String toHiragana(String katakana) {
        if (katakana == null || katakana.isEmpty()) {
            return "";
        }

        StringBuilder result = new StringBuilder(katakana.length());
        for (int i = 0; i < katakana.length(); i++) {
            char c = katakana.charAt(i);
            if (c >= KATAKANA_START && c <= KATAKANA_END) {
                result.append((char) (c - KANA_OFFSET));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * 平假名转片假名，便于把读音还原成词典标注形式做比较。
     */
    public String toKatakana(String hiragana) {
        if (hiragana == null || hiragana.isEmpty()) {
            return "";
        }

        StringBuilder result = new StringBuilder(hiragana.length());
        for (int i = 0; i < hiragana.length(); i++) {
            char c = hiragana.charAt(i);
            if (c >= '\u3041' && c <= '\u3096') {
                result.append((char) (c + KANA_OFFSET));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * 是否含有片假名，用于识别外来语。
     */
    public boolean containsKatakana(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= KATAKANA_START && c <= KATAKANA_END) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否含有汉字（CJK 统一表意文字），用于标记学习者最不会读的词。
     */
    public boolean containsKanji(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (isKanji(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否含有假名（平假名或片假名），用于区分标点与实词。
     */
    public boolean containsKana(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u3041' && c <= '\u3096') || (c >= KATAKANA_START && c <= KATAKANA_END)) {
                return true;
            }
        }
        return false;
    }

    private boolean isKanji(char c) {
        return (c >= '\u4E00' && c <= '\u9FFF')
                || (c >= '\u3400' && c <= '\u4DBF')
                || c == '\u3005';
    }
}