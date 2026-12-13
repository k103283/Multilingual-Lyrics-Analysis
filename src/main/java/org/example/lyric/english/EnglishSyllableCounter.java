
package org.example.lyric.english;

/**
 * 依据 IPA 字符串统计音节数（组员 C）。
 *
 * <p>每个元音音素构成一个音节核，双元音写作两个相邻的元音字符（如 eɪ、aɪ、oʊ），
 * 看作一个音节；长音符号 ː 不计入。切分演唱单元时用它控制单元长度（英语 8 至 12
 * 个音节）。</p>
 */
public class EnglishSyllableCounter {

    private static final String VOWEL_CHARS = "aæɑɒʌəɛɜɪiʊuɔoeɐɚɝɵø";

    /**
     * 统计 IPA 中的音节数。
     */
    public int count(String ipa) {
        if (ipa == null || ipa.isEmpty()) {
            return 0;
        }

        int count = 0;
        boolean inVowelGroup = false;

        for (int i = 0; i < ipa.length(); i++) {
            char c = ipa.charAt(i);
            if (isVowelChar(c)) {
                if (!inVowelGroup) {
                    count++;
                    inVowelGroup = true;
                }
            } else {
                inVowelGroup = false;
            }
        }
        return count;
    }

    private boolean isVowelChar(char c) {
        return VOWEL_CHARS.indexOf(c) >= 0;
    }
}
