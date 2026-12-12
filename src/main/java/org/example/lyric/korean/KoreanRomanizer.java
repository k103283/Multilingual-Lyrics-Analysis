
package org.example.lyric.korean;

public class KoreanRomanizer {

    private static final String[] INITIALS = {
            "g", "kk", "n", "d", "tt", "r", "m", "b",
            "pp", "s", "ss", "", "j", "jj", "ch", "k",
            "t", "p", "h"
    };

    private static final String[] MEDIALS = {
            "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye",
            "o", "wa", "wae", "oe", "yo", "u", "wo", "we",
            "wi", "yu", "eu", "ui", "i"
    };

    private static final String[] FINALS = {
            "", "k", "k", "ks", "n", "nj", "nh", "t",
            "l", "lk", "lm", "lb", "ls", "lt", "lp", "lh",
            "m", "p", "ps", "t", "t", "ng", "t", "t",
            "k", "t", "p", "t"
    };

    public String romanize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);

            if (ch >= 0xAC00 && ch <= 0xD7A3) {
                int code = ch - 0xAC00;
                int initial = code / (21 * 28);
                int medial = (code % (21 * 28)) / 28;
                int fin = code % 28;

                result.append(INITIALS[initial]);
                result.append(MEDIALS[medial]);
                result.append(FINALS[fin]);
            } else {
                result.append(ch);
            }
        }

        return result.toString();
    }
}
