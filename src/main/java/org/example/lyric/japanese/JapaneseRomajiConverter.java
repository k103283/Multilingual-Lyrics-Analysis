package org.example.lyric.japanese;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平假名转罗马字（赫本式 Hepburn）。
 *
 * <p>按设计文档 4.2 节实现「平假名转罗马字」一步，先整体匹配拗音，
 * 再处理五类必须单独处理的规则：</p>
 *
 * <ol>
 *   <li><b>助词与特殊假名</b>：は作助词读 wa、へ作助词读 e、を读 o。
 *       助词读音由 Kuromoji 的 Pronunciation 属性直接给出（は→ワ），
 *       因此本类只需按假名映射即可，无需再猜词性；</li>
 *   <li><b>拗音与拗长音</b>：きゃ、しゅ、ちょ 等组合先整体匹配，
 *       避免被拆成两个音节；</li>
 *   <li><b>促音</b>：小写「っ」不单独成音，把后一首节的辅音双写
 *       （ずっと → zutto，まっちゃ → matcha）；</li>
 *   <li><b>拨音</b>：「ん」一般写 n，后接 b、p、m 时写 m
 *       （しんぶん → shimbun），后接元音或 y 时写 n'（しんよう → shin'you）；</li>
 *   <li><b>长音</b>：默认保留假名逐字转写（おう → ou、えい → ei），
 *       便于学习者按假名逐个念出；片假名长音符「ー」按前一个元音重复
 *       （コーヒー → koohii）。</li>
 * </ol>
 */
public class JapaneseRomajiConverter {

    /** 拗音、外来语合拗音：两字符整体映射，必须先于单字符匹配 */
    private static final Map<String, String> DIGRAPHS = new LinkedHashMap<>();

    /** 单字符假名映射 */
    private static final Map<Character, String> MONOGRAPHS = new LinkedHashMap<>();

    /** 小写促音 */
    private static final char SOKUON = 'っ';

    /** 长音符 */
    private static final char LONG_VOWEL_MARK = 'ー';

    /** 拨音 */
    private static final char HATSUON = 'ん';

    static {
        // 拗音
        put("きゃ", "kya", "きゅ", "kyu", "きょ", "kyo", "きぇ", "kye");
        put("しゃ", "sha", "しゅ", "shu", "しょ", "sho", "しぇ", "she");
        put("ちゃ", "cha", "ちゅ", "chu", "ちょ", "cho", "ちぇ", "che");
        put("にゃ", "nya", "にゅ", "nyu", "にょ", "nyo");
        put("ひゃ", "hya", "ひゅ", "hyu", "ひょ", "hyo");
        put("みゃ", "mya", "みゅ", "myu", "みょ", "myo");
        put("りゃ", "rya", "りゅ", "ryu", "りょ", "ryo");
        put("ぎゃ", "gya", "ぎゅ", "gyu", "ぎょ", "gyo");
        put("じゃ", "ja", "じゅ", "ju", "じょ", "jo", "じぇ", "je");
        put("ぢゃ", "ja", "ぢゅ", "ju", "ぢょ", "jo");
        put("びゃ", "bya", "びゅ", "byu", "びょ", "byo");
        put("ぴゃ", "pya", "ぴゅ", "pyu", "ぴょ", "pyo");
        // 外来语常见的合拗音
        put("ふぁ", "fa", "ふぃ", "fi", "ふぇ", "fe", "ふぉ", "fo", "ふゅ", "fyu");
        put("てぃ", "ti", "てゅ", "tyu", "でぃ", "di", "でゅ", "dyu");
        put("とぅ", "tu", "どぅ", "du");
        put("うぃ", "wi", "うぇ", "we", "うぉ", "wo", "いぇ", "ye");
        put("ゔぁ", "va", "ゔぃ", "vi", "ゔぇ", "ve", "ゔぉ", "vo");
        put("つぁ", "tsa", "つぃ", "tsi", "つぇ", "tse", "つぉ", "tso");
        put("ずぃ", "zi", "すぃ", "si");

        // 清音
        put("あ", "a", "い", "i", "う", "u", "え", "e", "お", "o");
        put("か", "ka", "き", "ki", "く", "ku", "け", "ke", "こ", "ko");
        put("さ", "sa", "し", "shi", "す", "su", "せ", "se", "そ", "so");
        put("た", "ta", "ち", "chi", "つ", "tsu", "て", "te", "と", "to");
        put("な", "na", "に", "ni", "ぬ", "nu", "ね", "ne", "の", "no");
        put("は", "ha", "ひ", "hi", "ふ", "fu", "へ", "he", "ほ", "ho");
        put("ま", "ma", "み", "mi", "む", "mu", "め", "me", "も", "mo");
        put("や", "ya", "ゆ", "yu", "よ", "yo");
        put("ら", "ra", "り", "ri", "る", "ru", "れ", "re", "ろ", "ro");
        put("わ", "wa", "ゐ", "i", "ゑ", "e", "を", "o", "ん", "n");
        // 浊音、半浊音
        put("が", "ga", "ぎ", "gi", "ぐ", "gu", "げ", "ge", "ご", "go");
        put("ざ", "za", "じ", "ji", "ず", "zu", "ぜ", "ze", "ぞ", "zo");
        put("だ", "da", "ぢ", "ji", "づ", "zu", "で", "de", "ど", "do");
        put("ば", "ba", "び", "bi", "ぶ", "bu", "べ", "be", "ぼ", "bo");
        put("ぱ", "pa", "ぴ", "pi", "ぷ", "pu", "ぺ", "pe", "ぽ", "po");
        put("ゔ", "vu");
        // 小写假名单独出现时的兜底
        put("ぁ", "a", "ぃ", "i", "ぅ", "u", "ぇ", "e", "ぉ", "o");
        put("ゃ", "ya", "ゅ", "yu", "ょ", "yo", "ゎ", "wa", "ゕ", "ka", "ゖ", "ke");
    }

    private static void put(String... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            String kana = pairs[i];
            String romaji = pairs[i + 1];
            if (kana.length() == 1) {
                MONOGRAPHS.put(kana.charAt(0), romaji);
            } else {
                DIGRAPHS.put(kana, romaji);
            }
        }
    }

    /**
     * 平假名（或片假名）转赫本式罗马字。
     */
    public String toRomaji(String kana) {
        if (kana == null || kana.isEmpty()) {
            return "";
        }

        List<String> units = syllabify(kana);
        StringBuilder result = new StringBuilder();
        boolean pendingSokuon = false;

        for (int i = 0; i < units.size(); i++) {
            String unit = units.get(i);

            // 促音：记下来，等下一个音节出现时双写它的辅音
            if (unit.length() == 1 && unit.charAt(0) == SOKUON) {
                pendingSokuon = true;
                continue;
            }

            // 长音：重复前一个元音
            if (unit.length() == 1 && unit.charAt(0) == LONG_VOWEL_MARK) {
                result.append(lastVowel(result));
                pendingSokuon = false;
                continue;
            }

            String romaji = unitRomaji(unit);
            if (romaji.isEmpty()) {
                // 标点、空白等无法映射的字符：跳过，不打断促音配对
                continue;
            }

            // 拨音：按后一个音节的辅音决定写 n / m / n'
            if (unit.length() == 1 && unit.charAt(0) == HATSUON) {
                result.append(hatsuon(units, i));
                pendingSokuon = false;
                continue;
            }

            if (pendingSokuon) {
                result.append(sokuonConsonant(romaji));
                pendingSokuon = false;
            }

            result.append(romaji);
        }

        return result.toString();
    }

    /**
     * 结合词性处理助词的特殊读音：は 作助词读 wa、へ 读 e、を 读 o。
     *
     * @param kana         该词的振假名（平假名）
     * @param surface      词的表层文字，用于判断是否为单个助词
     * @param partOfSpeech 词性（Kuromoji 第一级，如「助詞」）
     */
    public String toRomaji(String kana, String surface, String partOfSpeech) {
        if ("助詞".equals(partOfSpeech) && surface != null) {
            switch (surface) {
                case "は":
                    return "wa";
                case "へ":
                    return "e";
                case "を":
                    return "o";
                default:
                    break;
            }
        }
        return toRomaji(kana);
    }

    /**
     * 把假名串拆成「音节单元」：优先两字符拗音，否则单字符。
     */
    private List<String> syllabify(String kana) {
        String hiragana = new JapaneseKanaConverter().toHiragana(kana);
        List<String> units = new ArrayList<>(hiragana.length());

        int i = 0;
        while (i < hiragana.length()) {
            if (i + 1 < hiragana.length()) {
                String pair = hiragana.substring(i, i + 2);
                if (DIGRAPHS.containsKey(pair)) {
                    units.add(pair);
                    i += 2;
                    continue;
                }
            }
            units.add(String.valueOf(hiragana.charAt(i)));
            i++;
        }
        return units;
    }

    private String unitRomaji(String unit) {
        if (unit.length() == 2) {
            return DIGRAPHS.getOrDefault(unit, "");
        }
        String romaji = MONOGRAPHS.get(unit.charAt(0));
        return romaji == null ? "" : romaji;
    }

    /**
     * 促音对应的辅音：ち 前写 t（matcha），し 前写 s（kesshin），つ 前写 t（kuttu）。
     */
    private String sokuonConsonant(String nextRomaji) {
        if (nextRomaji.startsWith("ch")) {
            return "t";
        }
        if (nextRomaji.startsWith("sh")) {
            return "s";
        }
        if (nextRomaji.startsWith("ts")) {
            return "t";
        }
        return nextRomaji.substring(0, 1);
    }

    /**
     * 拨音的表记：后接 b/p/m 写 m，后接元音或 y 写 n'，其余写 n。
     */
    private String hatsuon(List<String> units, int index) {
        String next = nextRomaji(units, index + 1);
        if (next.isEmpty()) {
            return "n";
        }
        char first = next.charAt(0);
        if (first == 'b' || first == 'p' || first == 'm') {
            return "m";
        }
        if (isVowel(first) || first == 'y') {
            return "n'";
        }
        return "n";
    }

    /**
     * 向后找第一个可映射的音节（跳过促音、长音符、标点）。
     */
    private String nextRomaji(List<String> units, int index) {
        for (int i = index; i < units.size(); i++) {
            String unit = units.get(i);
            char c = unit.charAt(0);
            if (unit.length() == 1 && (c == SOKUON || c == LONG_VOWEL_MARK)) {
                continue;
            }
            String romaji = unitRomaji(unit);
            if (!romaji.isEmpty()) {
                return romaji;
            }
        }
        return "";
    }

    private String lastVowel(StringBuilder text) {
        for (int i = text.length() - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (isVowel(c)) {
                return String.valueOf(c);
            }
        }
        return "u";
    }

    private boolean isVowel(char c) {
        return c == 'a' || c == 'i' || c == 'u' || c == 'e' || c == 'o';
    }
}