
package org.example.lyric.english;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 英语多音词（异读词）消歧（组员 C）。
 *
 * <p>CMU 词典对 read、live、close 这类词给出多个读音，但默认取第一项并不总是歌词
 * 中的读法（例如 read 的第一项是过去式 /red/）。本类维护一张“词 → 读音签名”
 * 的规则表，结合前一个词、后一个词与词性选择读音，并在结果中标记“多音”，提示
 * 学习者注意。规则覆盖歌词中常见的十余个异读词，其余多音词仍按词典第一项处理。</p>
 */
public class EnglishHeteronymResolver {

    private static final Set<String> HETERONYMS = Set.of(
            "read", "live", "lead", "wind", "tear", "close", "use",
            "bass", "record", "present", "minute", "does"
    );

    private static final Set<String> HAVE_FORMS = Set.of("have", "has", "had", "having");
    private static final Set<String> BE_FORMS = Set.of(
            "am", "is", "are", "was", "were", "be", "been", "being"
    );
    private static final Set<String> DETERMINERS_AND_POSSESSIVES = Set.of(
            "the", "a", "an", "this", "that", "these", "those", "my", "your",
            "his", "her", "its", "our", "their", "no", "any", "some", "every"
    );
    private static final Set<String> PAST_CUES = Set.of(
            "yesterday", "before", "already", "ago", "once", "then", "last"
    );
    private static final Set<String> VERB_PARTICLES = Set.of(
            "up", "down", "apart", "away", "off", "around", "through", "back",
            "in", "out", "over", "open", "it"
    );
    private static final Set<String> LIVE_ADJECTIVE_CONTEXT = Set.of(
            "music", "show", "concert", "stream", "band", "performance",
            "album", "tour", "tv", "studio", "audience", "broadcast"
    );
    private static final Set<String> MINUTE_ADJECTIVE_CONTEXT = Set.of(
            "detail", "details", "difference", "differences", "amount",
            "changes", "adjustment", "adjustments"
    );
    private static final Set<String> BASS_FISH_CONTEXT = Set.of(
            "fish", "fishing", "lake", "river", "sea", "ocean"
    );
    private static final Set<String> LEAD_METAL_CONTEXT = Set.of(
            "guitar", "paint", "pipe", "weight", "poisoning", "singer",
            "vocalist", "balloon"
    );

    /**
     * 判断一个词是否在异读词规则表内。
     */
    public boolean isHeteronym(String word) {
        return word != null && HETERONYMS.contains(word.toLowerCase(Locale.ROOT));
    }

    /**
     * 从候选读音中选择一个。
     *
     * @param word       小写词形
     * @param candidates 词典给出的全部读音（ARPAbet，带重音数字）
     * @param posTag     当前词的词性
     * @param previous   前一个词（小写，无标点；没有则为空串）
     * @param next       后一个词（小写，无标点；没有则为空串）
     */
    public List<String> resolve(
            String word,
            List<List<String>> candidates,
            String posTag,
            String previous,
            String next) {

        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }

        String key = word == null ? "" : word.toLowerCase(Locale.ROOT);
        String prev = normalize(previous);
        String following = normalize(next);

        switch (key) {
            case "read" -> {
                if (HAVE_FORMS.contains(prev)) {
                    return findBySignature(candidates, "R EH D");
                }
                if (PAST_CUES.contains(following)) {
                    return findBySignature(candidates, "R EH D");
                }
                List<String> present = findBySignature(candidates, "R IY D");
                return present != null ? present : candidates.get(0);
            }
            case "live" -> {
                boolean adjective = LIVE_ADJECTIVE_CONTEXT.contains(following)
                        || (BE_FORMS.contains(prev)
                        && !Set.of("in", "with", "for", "on", "at", "by", "to")
                        .contains(following));
                return findOrDefault(candidates,
                        adjective ? "L AY V" : "L IH V");
            }
            case "lead" -> {
                boolean metal = ("the".equals(prev) || "a".equals(prev))
                        && LEAD_METAL_CONTEXT.contains(following);
                return findOrDefault(candidates, metal ? "L EH D" : "L IY D");
            }
            case "wind" -> {
                boolean verb = VERB_PARTICLES.contains(following)
                        || "to".equals(prev);
                return findOrDefault(candidates, verb ? "W AY N D" : "W IH N D");
            }
            case "tear" -> {
                boolean verb = VERB_PARTICLES.contains(following);
                return findOrDefault(candidates, verb ? "T EH R" : "T IH R");
            }
            case "close" -> {
                boolean adjective = "to".equals(following)
                        || "by".equals(following)
                        || "enough".equals(following)
                        || BE_FORMS.contains(prev)
                        || Set.of("so", "too", "very").contains(prev);
                return findOrDefault(candidates, adjective ? "K L OW S" : "K L OW Z");
            }
            case "use" -> {
                boolean noun = DETERMINERS_AND_POSSESSIVES.contains(prev)
                        || Set.of("of", "for", "with", "in", "without").contains(prev)
                        || "of".equals(following);
                return findOrDefault(candidates, noun ? "Y UW S" : "Y UW Z");
            }
            case "record" -> {
                boolean noun = DETERMINERS_AND_POSSESSIVES.contains(prev);
                return findOrDefault(candidates, noun ? "R EH K ER D" : "R IH K AO R D");
            }
            case "present" -> {
                boolean noun = DETERMINERS_AND_POSSESSIVES.contains(prev)
                        || Set.of("at", "for", "on", "in").contains(prev);
                return findOrDefault(candidates, noun ? "P R EH Z AH N T" : "P R IY Z EH N T");
            }
            case "minute" -> {
                boolean adjective = MINUTE_ADJECTIVE_CONTEXT.contains(following);
                return findOrDefault(candidates, adjective ? "M AY N UW T" : "M IH N AH T");
            }
            case "bass" -> {
                boolean fish = BASS_FISH_CONTEXT.contains(following);
                return findOrDefault(candidates, fish ? "B AE S" : "B EY S");
            }
            case "does" -> {
                return findOrDefault(candidates, "D AH Z");
            }
            default -> {
                return candidates.get(0);
            }
        }
    }

    private List<String> findOrDefault(List<List<String>> candidates, String signature) {
        List<String> matched = findBySignature(candidates, signature);
        return matched != null ? matched : candidates.get(0);
    }

    private List<String> findBySignature(List<List<String>> candidates, String signature) {
        for (List<String> phonemes : candidates) {
            if (signatureOf(phonemes).equals(signature)) {
                return phonemes;
            }
        }
        return null;
    }

    private String signatureOf(List<String> phonemes) {
        StringBuilder signature = new StringBuilder();
        for (String phoneme : phonemes) {
            if (signature.length() > 0) {
                signature.append(' ');
            }
            signature.append(stripStress(phoneme));
        }
        return signature.toString();
    }

    private String stripStress(String phoneme) {
        int end = phoneme.length();
        while (end > 0 && Character.isDigit(phoneme.charAt(end - 1))) {
            end--;
        }
        return phoneme.substring(0, end).toUpperCase(Locale.ROOT);
    }

    private String normalize(String word) {
        return word == null ? "" : word.toLowerCase(Locale.ROOT).trim();
    }
}
