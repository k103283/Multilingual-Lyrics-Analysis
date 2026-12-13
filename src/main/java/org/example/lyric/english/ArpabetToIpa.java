
package org.example.lyric.english;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * ARPAbet 音素到国际音标（IPA）的映射（组员 C）。
 *
 * <p>CMU 词典给出的是 ARPAbet 音素串（如 {@code HH AH0 L OW1}），本类先按
 * “元音为音节核”把音素串切成音节，再依最大首音原则把元音间的辅音串分配给后一
 * 音节，最后逐音节拼出 IPA，并把重音数字 1、2 分别写成主重音「ˈ」与次重音
 * 「ˌ」。单音节词不标重音，避免歌词里每个词都出现重音符号。</p>
 */
public class ArpabetToIpa {

    private static final Set<String> VOWEL_BASES = Set.of(
            "AA", "AE", "AH", "AO", "AW", "AY", "EH", "ER",
            "EY", "IH", "IY", "OW", "OY", "UH", "UW"
    );

    private static final java.util.Map<String, String> CONSONANTS = java.util.Map.ofEntries(
            java.util.Map.entry("B", "b"),
            java.util.Map.entry("CH", "tʃ"),
            java.util.Map.entry("D", "d"),
            java.util.Map.entry("DH", "ð"),
            java.util.Map.entry("F", "f"),
            java.util.Map.entry("G", "ɡ"),
            java.util.Map.entry("HH", "h"),
            java.util.Map.entry("JH", "dʒ"),
            java.util.Map.entry("K", "k"),
            java.util.Map.entry("L", "l"),
            java.util.Map.entry("M", "m"),
            java.util.Map.entry("N", "n"),
            java.util.Map.entry("NG", "ŋ"),
            java.util.Map.entry("P", "p"),
            java.util.Map.entry("R", "ɹ"),
            java.util.Map.entry("S", "s"),
            java.util.Map.entry("SH", "ʃ"),
            java.util.Map.entry("T", "t"),
            java.util.Map.entry("TH", "θ"),
            java.util.Map.entry("V", "v"),
            java.util.Map.entry("W", "w"),
            java.util.Map.entry("Y", "j"),
            java.util.Map.entry("Z", "z"),
            java.util.Map.entry("ZH", "ʒ")
    );

    private static final java.util.Map<String, String> VOWELS = java.util.Map.ofEntries(
            java.util.Map.entry("AA", "ɑː"),
            java.util.Map.entry("AE", "æ"),
            java.util.Map.entry("AH", "ʌ"),
            java.util.Map.entry("AO", "ɔː"),
            java.util.Map.entry("AW", "aʊ"),
            java.util.Map.entry("AY", "aɪ"),
            java.util.Map.entry("EH", "e"),
            java.util.Map.entry("ER", "ɜːr"),
            java.util.Map.entry("EY", "eɪ"),
            java.util.Map.entry("IH", "ɪ"),
            java.util.Map.entry("IY", "iː"),
            java.util.Map.entry("OW", "oʊ"),
            java.util.Map.entry("OY", "ɔɪ"),
            java.util.Map.entry("UH", "ʊ"),
            java.util.Map.entry("UW", "uː")
    );

    // 英语允许出现在音节首的辅音组合，用于最大首音原则
    private static final Set<String> ALLOWED_ONSETS = buildAllowedOnsets();

    private static Set<String> buildAllowedOnsets() {
        String[] onsets = {
                "P", "T", "K", "B", "D", "G", "F", "V", "TH", "DH",
                "S", "Z", "SH", "ZH", "CH", "JH", "M", "N", "L", "R",
                "W", "Y", "HH",
                "P L", "P R", "B L", "B R", "T R", "D R", "K L", "K R",
                "G L", "G R", "F L", "F R", "TH R", "SH R",
                "S P", "S T", "S K", "S M", "S N", "S L", "S W",
                "S P L", "S P R", "S T R", "S K R", "S K W",
                "K W", "G W", "T W", "D W", "P Y", "B Y", "K Y", "M Y",
                "F Y", "V Y", "HH Y", "N Y", "L Y"
        };
        return new LinkedHashSet<>(List.of(onsets));
    }

    /**
     * 把 ARPAbet 音素串转换为 IPA 字符串。
     *
     * @param phonemes 形如 {@code [HH, AH0, L, OW1]} 的音素列表
     * @return 形如 {@code həˈloʊ} 的 IPA 字符串；空输入返回空串
     */
    public String toIpa(List<String> phonemes) {
        if (phonemes == null || phonemes.isEmpty()) {
            return "";
        }

        List<Syllable> syllables = syllabify(phonemes);
        if (syllables.isEmpty()) {
            // 没有元音（如 hmm），逐音素直出
            StringBuilder raw = new StringBuilder();
            for (String phoneme : phonemes) {
                raw.append(phonemeToIpa(phoneme));
            }
            return raw.toString();
        }

        boolean singleSyllable = syllables.size() == 1;
        StringBuilder result = new StringBuilder();

        for (Syllable syllable : syllables) {
            int stress = stressOf(syllable.nucleus());
            if (!singleSyllable) {
                if (stress == 1) {
                    result.append('ˈ');
                } else if (stress == 2) {
                    result.append('ˌ');
                }
            }
            for (String consonant : syllable.onset()) {
                result.append(phonemeToIpa(consonant));
            }
            result.append(vowelToIpa(syllable.nucleus()));
            for (String consonant : syllable.coda()) {
                result.append(phonemeToIpa(consonant));
            }
        }
        return result.toString();
    }

    /**
     * 单个音素的 IPA 写法（元音带重音数字时按重读形式处理）。
     */
    public String phonemeToIpa(String phoneme) {
        String base = baseOf(phoneme);
        if (VOWEL_BASES.contains(base)) {
            return vowelToIpa(phoneme);
        }
        return CONSONANTS.getOrDefault(base, base.toLowerCase(Locale.ROOT));
    }

    /**
     * 判断音素是否为元音。
     */
    public static boolean isVowel(String phoneme) {
        return phoneme != null && VOWEL_BASES.contains(baseOf(phoneme));
    }

    private String vowelToIpa(String phoneme) {
        String base = baseOf(phoneme);
        int stress = stressOf(phoneme);

        if ("AH".equals(base)) {
            return stress == 0 ? "ə" : "ʌ";
        }
        if ("ER".equals(base)) {
            return stress == 0 ? "ɚ" : "ɜːr";
        }
        return VOWELS.getOrDefault(base, base.toLowerCase(Locale.ROOT));
    }

    private static String baseOf(String phoneme) {
        if (phoneme == null || phoneme.isEmpty()) {
            return "";
        }
        int end = phoneme.length();
        while (end > 0 && Character.isDigit(phoneme.charAt(end - 1))) {
            end--;
        }
        return phoneme.substring(0, end).toUpperCase(Locale.ROOT);
    }

    private static int stressOf(String phoneme) {
        if (phoneme == null || phoneme.isEmpty()) {
            return 0;
        }
        char last = phoneme.charAt(phoneme.length() - 1);
        return Character.isDigit(last) ? last - '0' : 0;
    }

    /**
     * 以元音为核切分音节，并按最大首音原则分配元音之间的辅音。
     */
    private List<Syllable> syllabify(List<String> phonemes) {
        List<Syllable> syllables = new ArrayList<>();
        List<String> onset = new ArrayList<>();

        int index = 0;
        while (index < phonemes.size()) {
            String phoneme = phonemes.get(index);
            if (!isVowel(phoneme)) {
                onset.add(phoneme);
                index++;
                continue;
            }

            // 收集元音后的辅音串，直到下一个元音
            int next = index + 1;
            List<String> cluster = new ArrayList<>();
            while (next < phonemes.size() && !isVowel(phonemes.get(next))) {
                cluster.add(phonemes.get(next));
                next++;
            }

            List<String> coda = cluster;
            List<String> nextOnset = List.of();
            if (next < phonemes.size()) {
                nextOnset = maximalOnset(cluster);
                coda = cluster.subList(0, cluster.size() - nextOnset.size());
            }

            syllables.add(new Syllable(List.copyOf(onset), phoneme, List.copyOf(coda)));

            onset = new ArrayList<>(nextOnset);
            index = next;
        }

        return syllables;
    }

    /**
     * 在一个辅音串中取最长的合法首音后缀；没有合法组合时整体作前一首节的韵尾。
     */
    private List<String> maximalOnset(List<String> cluster) {
        for (int length = cluster.size(); length >= 1; length--) {
            List<String> suffix = cluster.subList(cluster.size() - length, cluster.size());
            if (ALLOWED_ONSETS.contains(String.join(" ", suffix))) {
                return List.copyOf(suffix);
            }
        }
        return List.of();
    }

    private record Syllable(List<String> onset, String nucleus, List<String> coda) {
    }
}
