
package org.example.lyric.english;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.example.lyric.processor.LanguageProcessor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * 英语歌词处理插件（组员 C）。
 *
 * <p>处理流程对应设计文档 4.4 节：保留撇号分词 → 口语缩写规范化 → CMU 词典查
 * 读音 → ARPAbet 转 IPA → 词典未收录词规则回退；随后按英语 8 至 12 个音节的
 * 阈值切分演唱单元。每个词同时输出词性、起止下标与标记（缩写、多音、OOV、
 * 数字），供界面渲染与生词表使用。</p>
 */
@Component
public class EnglishLanguageProcessor implements LanguageProcessor {

    // 标记名称，界面与测试共用
    public static final String FLAG_CONTRACTION = "缩写";

    public static final String FLAG_OOV = "OOV";

    public static final String FLAG_MULTI_PRONUNCIATION = "多音";

    public static final String FLAG_NUMBER = "数字";

    // 英语演唱单元的音节阈值
    private static final int MIN_UNIT_SYLLABLES = 8;

    private static final int MAX_UNIT_SYLLABLES = 12;

    private static final int MIN_REMAINING_SYLLABLES = 4;

    private static final Set<String> BREAK_WORDS = Set.of(
            "and", "or", "but", "so", "because", "if", "when", "while",
            "that", "which", "who", "whom", "whose", "to", "of", "in", "on",
            "at", "by", "for", "with", "from", "as", "than", "then", "till",
            "until", "the", "a", "an", "my", "your", "his", "her", "our",
            "their", "this", "these", "those", "there", "here"
    );

    private static final Set<Character> BOUNDARY_PUNCTUATION = Set.of(
            ',', '.', '?', '!', '\u2026', ';', ':', '\u2014', '\u2013'
    );

    private final EnglishTokenizer tokenizer;
    private final EnglishContractionNormalizer contractionNormalizer;
    private final CmuDictionary dictionary;
    private final ArpabetToIpa ipaConverter;
    private final EnglishG2pFallback g2pFallback;
    private final EnglishPosTagger posTagger;
    private final EnglishHeteronymResolver heteronymResolver;
    private final EnglishSyllableCounter syllableCounter;

    /**
     * Spring 与普通调用使用的默认构造器。
     */
    public EnglishLanguageProcessor() {
        this(new EnglishTokenizer(),
                new EnglishContractionNormalizer(),
                CmuDictionary.shared(),
                new ArpabetToIpa(),
                new EnglishG2pFallback(),
                new EnglishPosTagger(),
                new EnglishHeteronymResolver(),
                new EnglishSyllableCounter());
    }

    /**
     * 依赖注入构造器，便于单元测试替换词典与规则组件。
     */
    public EnglishLanguageProcessor(
            EnglishTokenizer tokenizer,
            EnglishContractionNormalizer contractionNormalizer,
            CmuDictionary dictionary,
            ArpabetToIpa ipaConverter,
            EnglishG2pFallback g2pFallback,
            EnglishPosTagger posTagger,
            EnglishHeteronymResolver heteronymResolver,
            EnglishSyllableCounter syllableCounter) {
        this.tokenizer = tokenizer;
        this.contractionNormalizer = contractionNormalizer;
        this.dictionary = dictionary;
        this.ipaConverter = ipaConverter;
        this.g2pFallback = g2pFallback;
        this.posTagger = posTagger;
        this.heteronymResolver = heteronymResolver;
        this.syllableCounter = syllableCounter;
    }

    @Override
    public String getLanguageCode() {
        return "en";
    }

    @Override
    public LyricLine processLine(String lyric) {
        LyricLine line = new LyricLine();
        line.setOriginalText(lyric);

        List<EnglishTokenizer.EnglishTokenSpan> spans = tokenizer.tokenize(lyric);
        List<String> tags = posTagger.tag(spans);
        List<Token> tokens = new ArrayList<>(spans.size());

        for (int i = 0; i < spans.size(); i++) {
            EnglishTokenizer.EnglishTokenSpan span = spans.get(i);
            Token token = new Token();
            token.setText(span.text());
            token.setPartOfSpeech(tags.get(i));
            token.setStart(span.start());
            token.setEnd(span.end());

            if (span.punctuation()) {
                token.setPronunciation("");
                tokens.add(token);
                continue;
            }

            Pronunciation pronunciation = pronounce(
                    span,
                    tags.get(i),
                    previousWord(spans, i),
                    nextWord(spans, i)
            );
            token.setPronunciation(pronunciation.ipa());
            for (String flag : pronunciation.flags()) {
                token.addFlag(flag);
            }
            token.setDifficult(pronunciation.difficult());
            tokens.add(token);
        }

        line.setTokens(tokens);
        line.setSingUnits(splitIntoSingUnits(tokens));
        return line;
    }

    /**
     * 为一个词生成 IPA 与标记。
     */
    private Pronunciation pronounce(
            EnglishTokenizer.EnglishTokenSpan span,
            String posTag,
            String previous,
            String next) {

        String text = span.text();
        if (span.number()) {
            return new Pronunciation(g2pFallback.toIpa(text),
                    List.of(FLAG_NUMBER), false);
        }

        String key = contractionNormalizer.lookupKey(text);
        List<String> flags = new ArrayList<>();

        List<List<String>> candidates = dictionary.lookup(key);
        boolean possessive = false;
        if (candidates.isEmpty() && key.endsWith("'s") && key.length() > 2) {
            candidates = dictionary.lookup(key.substring(0, key.length() - 2));
            possessive = true;
        }

        if (!candidates.isEmpty()) {
            List<String> phonemes = heteronymResolver.resolve(
                    key, candidates, posTag, previous, next);
            String ipa = ipaConverter.toIpa(phonemes);
            if (possessive) {
                ipa = ipa + "z";
            }

            // 只有真正的异读词才标“多音”；THE、A 这类弱读变体不打扰学习者
            boolean multi = heteronymResolver.isHeteronym(key);
            if (multi) {
                flags.add(FLAG_MULTI_PRONUNCIATION);
            }
            if (contractionNormalizer.isContraction(key)) {
                flags.add(FLAG_CONTRACTION);
            }
            return new Pronunciation(ipa, flags, multi);
        }

        Optional<String> expansion = contractionNormalizer.expansionOf(key);
        if (expansion.isPresent()) {
            String ipa = pronounceExpansion(expansion.get());
            flags.add(FLAG_CONTRACTION);
            return new Pronunciation(ipa, flags, false);
        }

        flags.add(FLAG_OOV);
        return new Pronunciation(g2pFallback.toIpa(key), flags, true);
    }

    /**
     * 把缩写展开后的多个词逐个注音，用空格连接。
     */
    private String pronounceExpansion(String expansion) {
        StringBuilder ipa = new StringBuilder();
        for (String part : expansion.split("\\s+")) {
            List<List<String>> candidates = dictionary.lookup(part);
            String partIpa;
            if (!candidates.isEmpty()) {
                partIpa = ipaConverter.toIpa(candidates.get(0));
            } else {
                partIpa = g2pFallback.toIpa(part);
            }
            if (ipa.length() > 0) {
                ipa.append(' ');
            }
            ipa.append(partIpa);
        }
        return ipa.toString();
    }

    @Override
    public List<SingUnit> splitIntoSingUnits(List<Token> tokens) {
        List<SingUnit> units = new ArrayList<>();
        if (tokens == null || tokens.isEmpty()) {
            return units;
        }

        for (List<Token> segment : splitByPunctuation(tokens)) {
            emitUnits(segment, units);
        }

        for (int i = 0; i < units.size(); i++) {
            units.get(i).setUnitNumber(i + 1);
        }
        return units;
    }

    /**
     * 先按标点做粗切；标点跟随前一个片段，行首标点并入后一个片段。
     */
    private List<List<Token>> splitByPunctuation(List<Token> tokens) {
        List<List<Token>> segments = new ArrayList<>();
        List<Token> current = new ArrayList<>();
        boolean hasWord = false;

        for (Token token : tokens) {
            current.add(token);
            if (!isPunctuation(token)) {
                hasWord = true;
            }
            if (isBoundary(token) && hasWord) {
                segments.add(current);
                current = new ArrayList<>();
                hasWord = false;
            }
        }

        if (!current.isEmpty()) {
            if (hasWord || segments.isEmpty()) {
                segments.add(current);
            } else {
                // 整行没有词，只有一个片段
                segments.add(current);
            }
        }
        return segments;
    }

    /**
     * 按 8 至 12 个音节把片段切分为演唱单元，优先在连词、介词后切分。
     */
    private void emitUnits(List<Token> segment, List<SingUnit> units) {
        if (segment.isEmpty()) {
            return;
        }

        int total = syllablesOf(segment, 0, segment.size());
        if (total <= MAX_UNIT_SYLLABLES) {
            units.add(createUnit(segment));
            return;
        }

        int start = 0;
        while (start < segment.size()) {
            int remaining = syllablesOf(segment, start, segment.size());
            if (remaining <= MAX_UNIT_SYLLABLES) {
                units.add(createUnit(segment.subList(start, segment.size())));
                break;
            }

            int cut = findCut(segment, start, true);
            if (cut < 0) {
                cut = findCut(segment, start, false);
            }
            if (cut < 0) {
                units.add(createUnit(segment.subList(start, segment.size())));
                break;
            }

            units.add(createUnit(segment.subList(start, cut)));
            start = cut;
        }
    }

    /**
     * 返回切分下标（不含）；优先在 BREAK_WORDS 之后切。
     */
    private int findCut(List<Token> segment, int start, boolean requireBreakWord) {
        int accumulated = 0;
        for (int i = start; i < segment.size(); i++) {
            accumulated += syllablesOf(segment.get(i));
            int remainingAfter = syllablesOf(segment, i + 1, segment.size());
            boolean longEnough = accumulated >= MIN_UNIT_SYLLABLES
                    && remainingAfter >= MIN_REMAINING_SYLLABLES;
            boolean withinLimit = accumulated <= MAX_UNIT_SYLLABLES;
            if (longEnough && (withinLimit || !requireBreakWord)) {
                if (!requireBreakWord || isBreakWord(segment.get(i))) {
                    return i + 1;
                }
            }
            if (accumulated > MAX_UNIT_SYLLABLES && !requireBreakWord) {
                break;
            }
        }
        return -1;
    }

    private boolean isBreakWord(Token token) {
        if (token == null || isPunctuation(token)) {
            return false;
        }
        return BREAK_WORDS.contains(token.getText().toLowerCase(Locale.ROOT));
    }

    private SingUnit createUnit(List<Token> tokens) {
        SingUnit unit = new SingUnit();
        unit.setTokens(new ArrayList<>(tokens));
        unit.setText(joinText(tokens));
        unit.setSyllableCount(syllablesOf(tokens, 0, tokens.size()));
        unit.setDifficult(tokens.stream().anyMatch(Token::isDifficult));
        return unit;
    }

    private String joinText(List<Token> tokens) {
        StringBuilder text = new StringBuilder();
        for (Token token : tokens) {
            if (isPunctuation(token)) {
                text.append(token.getText());
            } else {
                if (text.length() > 0) {
                    text.append(' ');
                }
                text.append(token.getText());
            }
        }
        return text.toString();
    }

    private int syllablesOf(List<Token> tokens, int from, int to) {
        int total = 0;
        for (int i = from; i < to; i++) {
            total += syllablesOf(tokens.get(i));
        }
        return total;
    }

    private int syllablesOf(Token token) {
        if (token == null || isPunctuation(token)) {
            return 0;
        }
        return syllableCounter.count(token.getPronunciation());
    }

    private boolean isPunctuation(Token token) {
        return "PUNCT".equals(token.getPartOfSpeech());
    }

    private boolean isBoundary(Token token) {
        if (!isPunctuation(token) || token.getText().isEmpty()) {
            return false;
        }
        return BOUNDARY_PUNCTUATION.contains(token.getText().charAt(0));
    }

    private String previousWord(List<EnglishTokenizer.EnglishTokenSpan> spans, int index) {
        for (int i = index - 1; i >= 0; i--) {
            if (spans.get(i).isWord()) {
                return spans.get(i).text().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    private String nextWord(List<EnglishTokenizer.EnglishTokenSpan> spans, int index) {
        for (int i = index + 1; i < spans.size(); i++) {
            if (spans.get(i).isWord()) {
                return spans.get(i).text().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    private record Pronunciation(String ipa, List<String> flags, boolean difficult) {
    }
}
