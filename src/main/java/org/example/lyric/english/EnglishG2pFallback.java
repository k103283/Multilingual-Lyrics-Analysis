
package org.example.lyric.english;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 词典未收录词的规则回退（组员 C）。
 *
 * <p>人名、拟声词、新造词在 CMU 词典中查不到。为了让整行歌词仍能注音，这里用
 * 字母组合到音素的规则生成近似读音：先匹配较长的字母组合（tion、ough、ph、ee
 * 等），再处理双写辅音、词尾不发音的 e 与“元音 + 辅音 + e”的长音规则，最后
 * 落到单字母的默认读音。输出统一标注 [OOV]，提示学习者这是规则推测的结果。</p>
 */
public class EnglishG2pFallback {

    private final ArpabetToIpa ipaConverter;

    public EnglishG2pFallback() {
        this(new ArpabetToIpa());
    }

    public EnglishG2pFallback(ArpabetToIpa ipaConverter) {
        this.ipaConverter = ipaConverter;
    }

    private enum Position {
        ANY, INITIAL, FINAL
    }

    private record Rule(String pattern, String phones, Position position) {
        boolean matches(String word, int index) {
            if (!word.startsWith(pattern, index)) {
                return false;
            }
            return switch (position) {
                case INITIAL -> index == 0;
                case FINAL -> index + pattern.length() == word.length();
                case ANY -> true;
            };
        }
    }

    // 顺序按长度从长到短排列，保证长组合优先匹配
    private static final List<Rule> RULES = List.of(
            new Rule("ough", "AO1", Position.ANY),
            new Rule("augh", "AO1", Position.ANY),
            new Rule("eigh", "EY1", Position.ANY),
            new Rule("tion", "SH AH0 N", Position.ANY),
            new Rule("sion", "ZH AH0 N", Position.ANY),
            new Rule("cious", "SH AH0 S", Position.ANY),
            new Rule("tious", "SH AH0 S", Position.ANY),
            new Rule("ture", "CH ER0", Position.ANY),
            new Rule("sure", "ZH ER0", Position.ANY),
            new Rule("igh", "AY1", Position.ANY),
            new Rule("tch", "CH", Position.ANY),
            new Rule("dge", "JH", Position.ANY),
            new Rule("sch", "S K", Position.ANY),
            new Rule("kn", "N", Position.INITIAL),
            new Rule("wr", "R", Position.INITIAL),
            new Rule("mb", "M", Position.FINAL),
            new Rule("mn", "M", Position.FINAL),
            new Rule("gh", "G", Position.INITIAL),
            new Rule("gh", "", Position.ANY),
            new Rule("ph", "F", Position.ANY),
            new Rule("sh", "SH", Position.ANY),
            new Rule("ch", "CH", Position.ANY),
            new Rule("th", "TH", Position.ANY),
            new Rule("wh", "W", Position.ANY),
            new Rule("ck", "K", Position.ANY),
            new Rule("ng", "NG", Position.ANY),
            new Rule("qu", "K W", Position.ANY),
            new Rule("ee", "IY1", Position.ANY),
            new Rule("ea", "IY1", Position.ANY),
            new Rule("oo", "UW1", Position.ANY),
            new Rule("ou", "AW1", Position.ANY),
            new Rule("ow", "OW1", Position.FINAL),
            new Rule("ow", "AW1", Position.ANY),
            new Rule("oa", "OW1", Position.ANY),
            new Rule("ai", "EY1", Position.ANY),
            new Rule("ay", "EY1", Position.ANY),
            new Rule("oi", "OY1", Position.ANY),
            new Rule("oy", "OY1", Position.ANY),
            new Rule("au", "AO1", Position.ANY),
            new Rule("aw", "AO1", Position.ANY),
            new Rule("ie", "AY1", Position.ANY),
            new Rule("ei", "EY1", Position.ANY),
            new Rule("ey", "EY1", Position.ANY),
            new Rule("ue", "UW1", Position.ANY),
            new Rule("ui", "UW1", Position.ANY),
            new Rule("ed", "D", Position.FINAL)
    );

    private static final List<String> DIGIT_WORDS = List.of(
            "zero", "one", "two", "three", "four",
            "five", "six", "seven", "eight", "nine"
    );

    private static final String VOWELS = "aeiouy";

    /**
     * 生成近似 ARPAbet 音素序列。
     */
    public List<String> phonemes(String word) {
        if (word == null || word.isBlank()) {
            return List.of();
        }

        String normalized = word.toLowerCase(Locale.ROOT)
                .replace('\u2019', '\'')
                .replace("-", " ")
                .replace("'", "")
                .trim();

        if (normalized.isEmpty()) {
            return List.of();
        }

        // 数字中的千分位与小数点不影响逐位读法
        if (normalized.matches("[0-9.,]+")) {
            normalized = normalized.replace(",", "").replace(".", "");
        }

        if (normalized.contains(" ")) {
            List<String> joined = new ArrayList<>();
            for (String part : normalized.split("\\s+")) {
                if (!part.isBlank()) {
                    joined.addAll(phonemes(part));
                }
            }
            return joined;
        }

        if (isDigits(normalized)) {
            List<String> digits = new ArrayList<>();
            for (int i = 0; i < normalized.length(); i++) {
                int digit = normalized.charAt(i) - '0';
                digits.addAll(phonemes(DIGIT_WORDS.get(digit)));
            }
            return digits;
        }

        List<String> phonemes = new ArrayList<>();
        boolean primaryAssigned = false;
        int index = 0;

        while (index < normalized.length()) {
            char current = normalized.charAt(index);

            // 词尾不发音的 e
            if (current == 'e' && index == normalized.length() - 1
                    && normalized.length() > 2) {
                index++;
                continue;
            }

            // 长组合规则
            Rule matched = null;
            for (Rule rule : RULES) {
                if (rule.matches(normalized, index)) {
                    matched = rule;
                    break;
                }
            }
            if (matched != null) {
                for (String phone : matched.phones().split(" ")) {
                    if (!phone.isBlank()) {
                        phonemes.add(phone);
                        if (ArpabetToIpa.isVowel(phone) && stressOf(phone) > 0) {
                            primaryAssigned = true;
                        }
                    }
                }
                index += matched.pattern().length();
                continue;
            }

            // 双写辅音只读一次
            if (index + 1 < normalized.length()
                    && current == normalized.charAt(index + 1)
                    && isConsonant(current) && isConsonant(normalized.charAt(index + 1))) {
                phonemes.add(consonantPhoneme(normalized, index));
                index += 2;
                continue;
            }

            // 元音 + 辅音 + 词尾 e → 长音
            if (isVowel(current) && isMagicE(normalized, index)) {
                String longVowel = longVowelOf(current);
                phonemes.add(withStress(longVowel, primaryAssigned));
                primaryAssigned = true;
                index++;
                continue;
            }

            if (current == 'y') {
                if (index == 0) {
                    phonemes.add("Y");
                } else if (index == normalized.length() - 1) {
                    phonemes.add(isShortWord(normalized) ? "AY1" : "IY0");
                } else {
                    phonemes.add(withStress("IH", primaryAssigned));
                    primaryAssigned = true;
                }
                index++;
                continue;
            }

            if (isVowel(current)) {
                phonemes.add(withStress(shortVowelOf(current), primaryAssigned));
                primaryAssigned = true;
                index++;
                continue;
            }

            if (isConsonant(current)) {
                phonemes.add(consonantPhoneme(normalized, index));
                index++;
                continue;
            }

            index++;
        }

        if (phonemes.stream().noneMatch(ArpabetToIpa::isVowel)) {
            phonemes.add("AH0");
        }
        return phonemes;
    }

    /**
     * 直接返回规则回退生成的 IPA。
     */
    public String toIpa(String word) {
        return ipaConverter.toIpa(phonemes(word));
    }

    private boolean isDigits(String word) {
        for (int i = 0; i < word.length(); i++) {
            if (!Character.isDigit(word.charAt(i))) {
                return false;
            }
        }
        return !word.isEmpty();
    }

    private boolean isShortWord(String word) {
        return word.length() <= 3;
    }

    private boolean isMagicE(String word, int vowelIndex) {
        if (vowelIndex + 2 != word.length() - 1) {
            return false;
        }
        char consonant = word.charAt(vowelIndex + 1);
        return isConsonant(consonant) && word.charAt(word.length() - 1) == 'e';
    }

    private String longVowelOf(char vowel) {
        return switch (vowel) {
            case 'a' -> "EY";
            case 'e' -> "IY";
            case 'i', 'y' -> "AY";
            case 'o' -> "OW";
            case 'u' -> "UW";
            default -> "AH";
        };
    }

    private String shortVowelOf(char vowel) {
        return switch (vowel) {
            case 'a' -> "AE";
            case 'e' -> "EH";
            case 'i', 'y' -> "IH";
            case 'o' -> "AA";
            case 'u' -> "AH";
            default -> "AH";
        };
    }

    private String withStress(String base, boolean primaryAssigned) {
        return base + (primaryAssigned ? "0" : "1");
    }

    private String consonantPhoneme(String word, int index) {
        char c = word.charAt(index);
        return switch (c) {
            case 'b' -> "B";
            case 'c' -> isSoftPosition(word, index) ? "S" : "K";
            case 'd' -> "D";
            case 'f' -> "F";
            case 'g' -> isSoftPosition(word, index) ? "JH" : "G";
            case 'h' -> "HH";
            case 'j' -> "JH";
            case 'k' -> "K";
            case 'l' -> "L";
            case 'm' -> "M";
            case 'n' -> "N";
            case 'p' -> "P";
            case 'q' -> "K";
            case 'r' -> "R";
            case 's' -> "S";
            case 't' -> "T";
            case 'v' -> "V";
            case 'w' -> "W";
            case 'x' -> "K S";
            case 'z' -> "Z";
            default -> "";
        };
    }

    private boolean isSoftPosition(String word, int index) {
        if (index + 1 >= word.length()) {
            return false;
        }
        char next = word.charAt(index + 1);
        return next == 'e' || next == 'i' || next == 'y';
    }

    private boolean isVowel(char c) {
        return VOWELS.indexOf(c) >= 0;
    }

    private boolean isConsonant(char c) {
        return Character.isLetter(c) && !isVowel(c);
    }

    private int stressOf(String phoneme) {
        if (phoneme.isEmpty()) {
            return 0;
        }
        char last = phoneme.charAt(phoneme.length() - 1);
        return Character.isDigit(last) ? last - '0' : 0;
    }
}
