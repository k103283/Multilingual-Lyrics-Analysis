package org.example.lyric.japanese;

/**
 * 日语音拍（モーラ）计数器。
 *
 * <p>日语没有“音节重音”，歌唱时一拍对应一个假名音拍，因此演唱单元的长度
 * 用音拍数衡量：拗音（きゃ、しゅ）的小写假名与前一个假名合为一拍，
 * 促音「っ」、拨音「ん」、长音符「ー」各独占一拍。</p>
 *
 * <p>例：きょう = 2 拍，ずっと = 3 拍，コーヒー = 4 拍，しんぶん = 4 拍。</p>
 */
public final class JapaneseMoraCounter {

    /** 不单独成拍的小写假名（拗音、外来语合拗音） */
    private static final String SMALL_KANA = "ぁぃぅぇぉゃゅょゎゕゖ";

    private JapaneseMoraCounter() {
    }

    /**
     * 统计平假名串的音拍数；非假名字符（标点、空白）不计入。
     */
    public static int count(String hiragana) {
        if (hiragana == null || hiragana.isEmpty()) {
            return 0;
        }

        int moras = 0;
        for (int i = 0; i < hiragana.length(); i++) {
            char c = hiragana.charAt(i);
            if (c == '\u30FC') {
                // 长音符「ー」独占一拍
                moras++;
            } else if (isKana(c) && SMALL_KANA.indexOf(c) < 0) {
                moras++;
            }
        }
        return moras;
    }

    /**
     * 从 Token.pronunciation 的「假名 romaji」格式中取出假名部分并计数。
     */
    public static int countPronunciation(String pronunciation) {
        if (pronunciation == null || pronunciation.isBlank()) {
            return 0;
        }
        int space = pronunciation.indexOf(' ');
        String kana = space < 0 ? pronunciation : pronunciation.substring(0, space);
        return count(kana);
    }

    private static boolean isKana(char c) {
        return (c >= '\u3041' && c <= '\u3096') || c == '\u30FC';
    }
}