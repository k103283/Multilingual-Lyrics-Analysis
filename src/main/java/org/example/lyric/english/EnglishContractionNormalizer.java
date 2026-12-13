
package org.example.lyric.english;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * 英语口语缩写与连读写法规范化（组员 C）。
 *
 * <p>歌词里大量出现 don't、gonna、wanna、'cause 这类写法。它们或者不在 CMU
 * 词典中，或者带撇号导致查表失败。这里维护一张“缩写 → 词典可查写法”的映射表，
 * 同时提供后缀规则兜底（n't、'll、're、've、'm、'd、-in'），用于词典未收录时的
 * 音标回退，并在结果中标记“缩写”，让学习者知道原文被还原过。</p>
 */
public class EnglishContractionNormalizer {

    // 固定写法优先于后缀规则，避免 can't → *ca not 之类的错误还原
    private static final Map<String, String> EXPLICIT_EXPANSIONS = new LinkedHashMap<>();

    static {
        // 否定缩写
        EXPLICIT_EXPANSIONS.put("don't", "do not");
        EXPLICIT_EXPANSIONS.put("doesn't", "does not");
        EXPLICIT_EXPANSIONS.put("didn't", "did not");
        EXPLICIT_EXPANSIONS.put("can't", "cannot");
        EXPLICIT_EXPANSIONS.put("won't", "will not");
        EXPLICIT_EXPANSIONS.put("wouldn't", "would not");
        EXPLICIT_EXPANSIONS.put("shouldn't", "should not");
        EXPLICIT_EXPANSIONS.put("couldn't", "could not");
        EXPLICIT_EXPANSIONS.put("mustn't", "must not");
        EXPLICIT_EXPANSIONS.put("needn't", "need not");
        EXPLICIT_EXPANSIONS.put("isn't", "is not");
        EXPLICIT_EXPANSIONS.put("aren't", "are not");
        EXPLICIT_EXPANSIONS.put("wasn't", "was not");
        EXPLICIT_EXPANSIONS.put("weren't", "were not");
        EXPLICIT_EXPANSIONS.put("haven't", "have not");
        EXPLICIT_EXPANSIONS.put("hasn't", "has not");
        EXPLICIT_EXPANSIONS.put("hadn't", "had not");
        EXPLICIT_EXPANSIONS.put("ain't", "is not");
        EXPLICIT_EXPANSIONS.put("let's", "let us");

        // be / have / will 缩写
        EXPLICIT_EXPANSIONS.put("i'm", "i am");
        EXPLICIT_EXPANSIONS.put("you're", "you are");
        EXPLICIT_EXPANSIONS.put("we're", "we are");
        EXPLICIT_EXPANSIONS.put("they're", "they are");
        EXPLICIT_EXPANSIONS.put("he's", "he is");
        EXPLICIT_EXPANSIONS.put("she's", "she is");
        EXPLICIT_EXPANSIONS.put("it's", "it is");
        EXPLICIT_EXPANSIONS.put("that's", "that is");
        EXPLICIT_EXPANSIONS.put("there's", "there is");
        EXPLICIT_EXPANSIONS.put("what's", "what is");
        EXPLICIT_EXPANSIONS.put("who's", "who is");
        EXPLICIT_EXPANSIONS.put("here's", "here is");
        EXPLICIT_EXPANSIONS.put("where's", "where is");
        EXPLICIT_EXPANSIONS.put("how's", "how is");
        EXPLICIT_EXPANSIONS.put("i've", "i have");
        EXPLICIT_EXPANSIONS.put("you've", "you have");
        EXPLICIT_EXPANSIONS.put("we've", "we have");
        EXPLICIT_EXPANSIONS.put("they've", "they have");
        EXPLICIT_EXPANSIONS.put("i'll", "i will");
        EXPLICIT_EXPANSIONS.put("you'll", "you will");
        EXPLICIT_EXPANSIONS.put("he'll", "he will");
        EXPLICIT_EXPANSIONS.put("she'll", "she will");
        EXPLICIT_EXPANSIONS.put("we'll", "we will");
        EXPLICIT_EXPANSIONS.put("they'll", "they will");
        EXPLICIT_EXPANSIONS.put("it'll", "it will");
        EXPLICIT_EXPANSIONS.put("i'd", "i would");
        EXPLICIT_EXPANSIONS.put("you'd", "you would");
        EXPLICIT_EXPANSIONS.put("he'd", "he would");
        EXPLICIT_EXPANSIONS.put("she'd", "she would");
        EXPLICIT_EXPANSIONS.put("we'd", "we would");
        EXPLICIT_EXPANSIONS.put("they'd", "they would");

        // 口语连读与省略写法
        EXPLICIT_EXPANSIONS.put("gonna", "going to");
        EXPLICIT_EXPANSIONS.put("wanna", "want to");
        EXPLICIT_EXPANSIONS.put("gotta", "got to");
        EXPLICIT_EXPANSIONS.put("lemme", "let me");
        EXPLICIT_EXPANSIONS.put("gimme", "give me");
        EXPLICIT_EXPANSIONS.put("kinda", "kind of");
        EXPLICIT_EXPANSIONS.put("sorta", "sort of");
        EXPLICIT_EXPANSIONS.put("outta", "out of");
        EXPLICIT_EXPANSIONS.put("dunno", "do not know");
        EXPLICIT_EXPANSIONS.put("coulda", "could have");
        EXPLICIT_EXPANSIONS.put("shoulda", "should have");
        EXPLICIT_EXPANSIONS.put("woulda", "would have");
        EXPLICIT_EXPANSIONS.put("musta", "must have");
        EXPLICIT_EXPANSIONS.put("c'mon", "come on");
        EXPLICIT_EXPANSIONS.put("ma'am", "madam");
        EXPLICIT_EXPANSIONS.put("y'all", "you all");
        EXPLICIT_EXPANSIONS.put("ya", "you");
        EXPLICIT_EXPANSIONS.put("'cause", "because");
        EXPLICIT_EXPANSIONS.put("'em", "them");
        EXPLICIT_EXPANSIONS.put("'til", "until");
        EXPLICIT_EXPANSIONS.put("'bout", "about");
        EXPLICIT_EXPANSIONS.put("'round", "around");
        EXPLICIT_EXPANSIONS.put("'n'", "and");
        EXPLICIT_EXPANSIONS.put("ne'er", "never");
        EXPLICIT_EXPANSIONS.put("e'er", "ever");
        EXPLICIT_EXPANSIONS.put("o'er", "over");
        EXPLICIT_EXPANSIONS.put("nothin'", "nothing");
        EXPLICIT_EXPANSIONS.put("somethin'", "something");
        EXPLICIT_EXPANSIONS.put("givin'", "giving");
        EXPLICIT_EXPANSIONS.put("lovin'", "loving");
        EXPLICIT_EXPANSIONS.put("waitin'", "waiting");
        EXPLICIT_EXPANSIONS.put("runnin'", "running");
        EXPLICIT_EXPANSIONS.put("comin'", "coming");
    }

    /**
     * 把弯引号、全角撇号统一为直撇号并转小写，作为查表键。
     */
    public String lookupKey(String word) {
        if (word == null) {
            return "";
        }
        String key = normalizeApostrophes(word.trim()).toLowerCase(Locale.ROOT);
        return trimPunctuation(key);
    }

    /**
     * 仅统一撇号写法，保留大小写。
     */
    public String normalizeApostrophes(String text) {
        if (text == null) {
            return "";
        }
        return text
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u02BC', '\'')
                .replace('\u0060', '\'')
                .replace('\u00B4', '\'');
    }

    /**
     * 判断一个词是否为口语缩写/连读写法。
     */
    public boolean isContraction(String word) {
        String key = lookupKey(word);
        if (key.isEmpty()) {
            return false;
        }
        if (EXPLICIT_EXPANSIONS.containsKey(key)) {
            return true;
        }
        return key.endsWith("n't")
                || key.endsWith("'ll")
                || key.endsWith("'re")
                || key.endsWith("'ve")
                || key.endsWith("'m")
                || key.endsWith("'d")
                || (key.endsWith("in'") && key.length() > 4);
    }

    /**
     * 返回词典可查的展开写法；不是缩写时返回 empty。
     */
    public Optional<String> expansionOf(String word) {
        String key = lookupKey(word);
        if (key.isEmpty()) {
            return Optional.empty();
        }

        String explicit = EXPLICIT_EXPANSIONS.get(key);
        if (explicit != null) {
            return Optional.of(explicit);
        }

        if (key.endsWith("n't") && key.length() > 3) {
            return Optional.of(key.substring(0, key.length() - 3) + " not");
        }
        if (key.endsWith("'ll") && key.length() > 3) {
            return Optional.of(key.substring(0, key.length() - 3) + " will");
        }
        if (key.endsWith("'re") && key.length() > 3) {
            return Optional.of(key.substring(0, key.length() - 3) + " are");
        }
        if (key.endsWith("'ve") && key.length() > 3) {
            return Optional.of(key.substring(0, key.length() - 3) + " have");
        }
        if (key.endsWith("'m") && key.length() > 2) {
            return Optional.of(key.substring(0, key.length() - 2) + " am");
        }
        if (key.endsWith("'d") && key.length() > 2) {
            return Optional.of(key.substring(0, key.length() - 2) + " would");
        }
        if (key.endsWith("in'") && key.length() > 4) {
            return Optional.of(key.substring(0, key.length() - 1) + "g");
        }
        return Optional.empty();
    }

    // 去掉首尾标点，但保留撇号
    private String trimPunctuation(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && !Character.isLetterOrDigit(text.charAt(start))
                && text.charAt(start) != '\'') {
            start++;
        }
        while (end > start && !Character.isLetterOrDigit(text.charAt(end - 1))
                && text.charAt(end - 1) != '\'') {
            end--;
        }
        return text.substring(start, end);
    }
}
