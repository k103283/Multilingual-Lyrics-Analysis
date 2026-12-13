
package org.example.lyric.english;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 英语词性标注器（组员 C）。
 *
 * <p>歌词分析不需要完整的统计词性标注器，这里采用“功能词表 + 后缀规则 + 上下文
 * 修正”的规则方法，输出 DT、NN、VB、JJ 等简化词性。它的作用有两个：一是满足
 * 功能需求 FR3 对词性的要求，二是为多音词（read、live、close 等）的读音选择提供
 * 上下文依据。</p>
 */
public class EnglishPosTagger {

    private static final Set<String> DETERMINERS = Set.of(
            "the", "a", "an", "this", "that", "these", "those", "some", "any",
            "no", "every", "each", "all", "both", "few", "many", "much",
            "another", "either", "neither", "such", "what", "which", "whose"
    );

    private static final Set<String> POSSESSIVES = Set.of(
            "my", "your", "his", "her", "its", "our", "their", "thy"
    );

    private static final Set<String> PRONOUNS = Set.of(
            "i", "you", "he", "she", "it", "we", "they",
            "me", "him", "us", "them",
            "myself", "yourself", "himself", "herself", "itself",
            "ourselves", "yourselves", "themselves",
            "someone", "somebody", "something", "anyone", "anybody",
            "anything", "everyone", "everybody", "everything",
            "nobody", "nothing", "none"
    );

    private static final Set<String> PREPOSITIONS = Set.of(
            "of", "in", "on", "at", "by", "for", "with", "without", "about",
            "into", "over", "under", "through", "between", "after", "before",
            "during", "around", "up", "down", "out", "off", "from", "across",
            "along", "among", "against", "toward", "towards", "upon", "within",
            "behind", "beyond", "inside", "outside", "near", "since", "until",
            "per", "via", "despite", "except", "besides"
    );

    private static final Set<String> CONJUNCTIONS = Set.of(
            "and", "or", "but", "so", "yet", "nor", "because", "if", "when",
            "while", "though", "although", "than", "as", "unless", "until",
            "whether", "whereas", "since"
    );

    private static final Set<String> MODALS = Set.of(
            "will", "would", "can", "could", "shall", "should", "may", "might",
            "must", "ought", "need", "dare"
    );

    private static final Set<String> AUXILIARIES = Set.of(
            "am", "is", "are", "was", "were", "be", "been", "being",
            "have", "has", "had", "having",
            "do", "does", "did", "doing", "done",
            "get", "gets", "got", "gotten", "getting"
    );

    private static final Set<String> ADVERBS = Set.of(
            "not", "never", "always", "just", "still", "very", "too", "only",
            "even", "ever", "again", "soon", "now", "then", "here", "there",
            "almost", "already", "also", "away", "back", "maybe", "perhaps",
            "really", "quite", "rather", "somehow", "together",
            "tonight", "today", "tomorrow", "yesterday", "forever", "once",
            "twice", "else", "instead", "anyway", "however", "therefore"
    );

    private static final Set<String> INTERJECTIONS = Set.of(
            "oh", "ooh", "yeah", "yea", "hey", "ah", "aah", "la", "na", "woo",
            "whoa", "hmm", "mm", "shh", "wow", "yay", "uh", "huh", "ay"
    );

    private static final Set<String> ADJECTIVES = Set.of(
            "good", "bad", "happy", "sad", "beautiful", "pretty", "ugly",
            "big", "small", "little", "long", "short", "high", "low", "new",
            "old", "young", "hot", "cold", "warm", "cool", "dark", "bright",
            "right", "wrong", "true", "false", "sure", "free", "easy", "hard",
            "strong", "weak", "rich", "poor", "sweet", "bitter", "wild",
            "quiet", "loud", "fast", "slow", "deep", "shallow", "empty", "full"
    );

    private final EnglishContractionNormalizer contractionNormalizer;

    public EnglishPosTagger() {
        this(new EnglishContractionNormalizer());
    }

    public EnglishPosTagger(EnglishContractionNormalizer contractionNormalizer) {
        this.contractionNormalizer = contractionNormalizer;
    }

    /**
     * 对一行歌词中的词与标点标注词性。
     */
    public List<String> tag(List<EnglishTokenizer.EnglishTokenSpan> tokens) {
        List<String> tags = new ArrayList<>(tokens.size());

        for (int i = 0; i < tokens.size(); i++) {
            EnglishTokenizer.EnglishTokenSpan token = tokens.get(i);
            tags.add(tagOf(token, i, tokens));
        }

        // 第二遍：根据左侧词性修正“疑似名词”，提高动词判定
        for (int i = 0; i < tags.size(); i++) {
            String tag = tags.get(i);
            String previous = i > 0 ? tags.get(i - 1) : "";
            if ("NN".equals(tag)) {
                if ("PRP".equals(previous) || "MD".equals(previous)
                        || "TO".equals(previous) || "CONTR".equals(previous)) {
                    tags.set(i, "VB");
                }
            }
        }
        return tags;
    }

    private String tagOf(
            EnglishTokenizer.EnglishTokenSpan token,
            int index,
            List<EnglishTokenizer.EnglishTokenSpan> tokens) {

        if (token.punctuation()) {
            return "PUNCT";
        }
        if (token.number()) {
            return "CD";
        }

        String word = token.text().toLowerCase(Locale.ROOT);

        if (DETERMINERS.contains(word)) {
            return "DT";
        }
        if (POSSESSIVES.contains(word)) {
            return "PRP$";
        }
        if (PRONOUNS.contains(word)) {
            return "PRP";
        }
        if (MODALS.contains(word)) {
            return "MD";
        }
        if (AUXILIARIES.contains(word)) {
            return auxiliaryTag(word);
        }
        if ("to".equals(word)) {
            return "TO";
        }
        if (CONJUNCTIONS.contains(word)) {
            return "CC";
        }
        if (PREPOSITIONS.contains(word)) {
            return "IN";
        }
        if (ADVERBS.contains(word)) {
            return "RB";
        }
        if (INTERJECTIONS.contains(word)) {
            return "UH";
        }
        if (ADJECTIVES.contains(word)) {
            return "JJ";
        }
        if (contractionNormalizer.isContraction(word)) {
            return "CONTR";
        }

        // 后缀规则
        if (word.endsWith("ing") && word.length() > 4) {
            return "VBG";
        }
        if (word.endsWith("ed") && word.length() > 3) {
            return "VBD";
        }
        if (word.endsWith("ly") && word.length() > 3) {
            return "RB";
        }
        if (word.endsWith("est") && word.length() > 4) {
            return "JJS";
        }
        if (word.endsWith("er") && word.length() > 4) {
            return "JJR";
        }
        if (word.endsWith("s") && word.length() > 2
                && !word.endsWith("ss") && !word.endsWith("us")
                && !word.endsWith("is")) {
            return "NNS";
        }

        // 句首之外的大写词倾向专有名词
        if (index > 0 && !token.text().isEmpty()
                && Character.isUpperCase(token.text().charAt(0))
                && !isAllUpper(token.text())) {
            return "NNP";
        }

        // 单数可数/不可数名词的默认标签
        return "NN";
    }

    private String auxiliaryTag(String word) {
        return switch (word) {
            case "am", "are", "have", "do", "get" -> "VBP";
            case "is", "has", "does", "gets" -> "VBZ";
            case "was", "were", "had", "did", "got" -> "VBD";
            case "been", "done", "gotten" -> "VBN";
            case "being", "having", "doing", "getting" -> "VBG";
            default -> "VB";
        };
    }

    private boolean isAllUpper(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))
                    && !Character.isUpperCase(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
