package org.example.lyric.core;

import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * 通用演唱单元切分器（组员 B）。
 *
 * <p>对应设计文档 4.5 节：注音只解决“念什么”，切分解决“在哪换气”。
 * 规则按五步依序执行：</p>
 *
 * <ol>
 *   <li>先按逗号、句号、问号、感叹号、省略号等标点做粗切，标点跟随前一片段；</li>
 *   <li>再按语种设定的音节阈值判断片段是否过长；</li>
 *   <li>过长时累计到音节下限后，<b>优先在助词、介词、连词之后</b>切分；</li>
 *   <li>切分后过短（少于 {@code minFragmentSyllables}）的碎片与前一片段合并；</li>
 *   <li>保留每个单元与原文的对应关系（tokens），供界面按行渲染与高亮。</li>
 * </ol>
 *
 * <p>阈值、优先切分词表、音节计数方式与标点判定全部由构造参数传入，
 * 因此日语（12 至 16 个假名）、韩语（10 至 14 个音节）、英语（8 至 12 个音节）
 * 可以共用同一套算法，各语言的差异只体现在配置上。</p>
 */
public class SingUnitSplitter {

    /**
     * 切分后允许出现的最短单元；短于此值视为“换不过气”的碎片，与前一片段合并。
     */
    public static final int DEFAULT_MIN_FRAGMENT_SYLLABLES = 4;

    /**
     * 常见的断句标点，片段在这些标点之后切开。
     */
    private static final Set<Character> DEFAULT_BOUNDARY_PUNCTUATION = Set.of(
            ',', '.', '?', '!', '\u2026', ';', ':', '\u2014', '\u2013',
            '\u3001', '\u3002', '\uFF0C', '\uFF01', '\uFF1F', '\uFF1B', '\uFF1A'
    );

    private final int minSyllables;

    private final int maxSyllables;

    private final int minFragmentSyllables;

    private final Set<String> breakWords;

    private final Set<Character> boundaryPunctuation;

    private final ToIntFunction<Token> syllableCounter;

    private final Predicate<Token> punctuationPredicate;

    private final boolean spaceSeparated;

    /**
     * 完整构造器。
     *
     * @param minSyllables            一个完整演唱单元的理想音节下限
     * @param maxSyllables            一个演唱单元允许的最大音节数
     * @param breakWords              可以优先在其后换气的词（助词、介词、连词）
     * @param syllableCounter         音节计数方式，不同语种不同（假名、谚文音节、IPA 音节）
     * @param punctuationPredicate    判断一个 Token 是否为标点
     * @param spaceSeparated          重建单元文本时词与词之间是否加空格（英语 true，日语/韩语 false）
     */
    public SingUnitSplitter(
            int minSyllables,
            int maxSyllables,
            Set<String> breakWords,
            ToIntFunction<Token> syllableCounter,
            Predicate<Token> punctuationPredicate,
            boolean spaceSeparated) {
        this(minSyllables, maxSyllables, DEFAULT_MIN_FRAGMENT_SYLLABLES,
                breakWords, syllableCounter, punctuationPredicate, spaceSeparated);
    }

    public SingUnitSplitter(
            int minSyllables,
            int maxSyllables,
            int minFragmentSyllables,
            Set<String> breakWords,
            ToIntFunction<Token> syllableCounter,
            Predicate<Token> punctuationPredicate,
            boolean spaceSeparated) {
        if (maxSyllables <= 0 || minSyllables <= 0 || minSyllables > maxSyllables) {
            throw new IllegalArgumentException("音节阈值不合法：" + minSyllables + " 至 " + maxSyllables);
        }
        this.minSyllables = minSyllables;
        this.maxSyllables = maxSyllables;
        this.minFragmentSyllables = Math.max(1, minFragmentSyllables);
        this.breakWords = breakWords == null ? Set.of() : breakWords;
        this.boundaryPunctuation = DEFAULT_BOUNDARY_PUNCTUATION;
        this.syllableCounter = syllableCounter;
        this.punctuationPredicate = punctuationPredicate;
        this.spaceSeparated = spaceSeparated;
    }

    /**
     * 日语配置：12 至 16 个假名，优先在 は、が、の、を 等助词后切分。
     */
    public static SingUnitSplitter forJapanese(
            ToIntFunction<Token> syllableCounter,
            Predicate<Token> punctuationPredicate) {
        return new SingUnitSplitter(
                12, 16,
                Set.of("は", "が", "の", "を", "に", "で", "と", "も", "へ",
                        "から", "まで", "ので", "のに", "けど", "けれど"),
                syllableCounter, punctuationPredicate, false);
    }

    /**
     * 韩语配置：10 至 14 个音节，优先在 의、에、에서 等助词后切分。
     */
    public static SingUnitSplitter forKorean(
            ToIntFunction<Token> syllableCounter,
            Predicate<Token> punctuationPredicate) {
        return new SingUnitSplitter(
                10, 14,
                Set.of("의", "에", "에서", "에게", "으로", "로", "와", "과",
                        "은", "는", "이", "가", "을", "를", "도", "만"),
                syllableCounter, punctuationPredicate, false);
    }

    /**
     * 英语配置：8 至 12 个音节，优先在 and、but、the 等词后切分。
     */
    public static SingUnitSplitter forEnglish(
            ToIntFunction<Token> syllableCounter,
            Predicate<Token> punctuationPredicate) {
        return new SingUnitSplitter(
                8, 12,
                Set.of("and", "or", "but", "so", "because", "if", "when",
                        "that", "which", "to", "of", "in", "on", "at", "by",
                        "for", "with", "from", "the", "a", "an", "my", "your"),
                syllableCounter, punctuationPredicate, true);
    }

    /**
     * 把一行歌词的 token 序列切分为演唱单元。
     */
    public List<SingUnit> split(List<Token> tokens) {
        List<SingUnit> units = new ArrayList<>();
        if (tokens == null || tokens.isEmpty()) {
            return units;
        }

        for (List<Token> segment : splitByPunctuation(tokens)) {
            emitSegment(segment, units);
        }

        for (int i = 0; i < units.size(); i++) {
            units.get(i).setUnitNumber(i + 1);
        }
        return units;
    }

    /**
     * 第一步：按标点粗切。标点跟随前一个片段，行首标点并入后一个片段。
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
            segments.add(current);
        }
        return segments;
    }

    /**
     * 第二步至第四步：按音节阈值把片段切成单元，并把过短的尾部碎片与前一单元合并。
     */
    private void emitSegment(List<Token> segment, List<SingUnit> target) {
        if (segment.isEmpty()) {
            return;
        }

        List<SingUnit> local = new ArrayList<>();
        int total = syllablesOf(segment, 0, segment.size());

        if (total <= maxSyllables) {
            local.add(createUnit(segment));
        } else {
            int start = 0;
            while (start < segment.size()) {
                int remaining = syllablesOf(segment, start, segment.size());
                if (remaining <= maxSyllables) {
                    local.add(createUnit(segment.subList(start, segment.size())));
                    break;
                }

                int cut = findCut(segment, start, true);
                if (cut < 0) {
                    cut = findCut(segment, start, false);
                }
                if (cut < 0) {
                    local.add(createUnit(segment.subList(start, segment.size())));
                    break;
                }
                local.add(createUnit(segment.subList(start, cut)));
                start = cut;
            }
        }

        mergeTrailingFragment(local);
        target.addAll(local);
    }

    /**
     * 第四步：尾部单元过短时与前一个单元合并，避免出现无法换气的碎片。
     */
    private void mergeTrailingFragment(List<SingUnit> local) {
        if (local.size() < 2) {
            return;
        }

        SingUnit last = local.get(local.size() - 1);
        if (last.getSyllableCount() >= minFragmentSyllables) {
            return;
        }

        SingUnit previous = local.get(local.size() - 2);
        List<Token> merged = new ArrayList<>(previous.getTokens());
        merged.addAll(last.getTokens());
        local.set(local.size() - 2, createUnit(merged));
        local.remove(local.size() - 1);
    }

    /**
     * 寻找切分位置（返回不含的下标）。
     *
     * <p>{@code requireBreakWord} 为 true 时只接受助词/连词之后的位置，且要求后面
     * 还有足够长的内容；为 false 时退化为「累计到音节下限就切」，保证单元不超过上限。</p>
     */
    private int findCut(List<Token> segment, int start, boolean requireBreakWord) {
        int accumulated = 0;

        for (int i = start; i < segment.size(); i++) {
            accumulated += syllablesOf(segment.get(i));

            if (accumulated > maxSyllables) {
                break;
            }
            if (accumulated < minSyllables) {
                continue;
            }

            if (!requireBreakWord) {
                return i + 1;
            }

            int remainingAfter = syllablesOf(segment, i + 1, segment.size());
            if (remainingAfter >= minFragmentSyllables && isBreakWord(segment.get(i))) {
                return i + 1;
            }
        }
        return -1;
    }

    private boolean isBreakWord(Token token) {
        if (token == null || isPunctuation(token)) {
            return false;
        }
        String text = token.getText();
        return text != null && breakWords.contains(text.toLowerCase());
    }

    private boolean isPunctuation(Token token) {
        return token != null && punctuationPredicate.test(token);
    }

    private boolean isBoundary(Token token) {
        if (!isPunctuation(token) || token.getText() == null || token.getText().isEmpty()) {
            return false;
        }
        return boundaryPunctuation.contains(token.getText().charAt(0));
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
        return Math.max(0, syllableCounter.applyAsInt(token));
    }

    private SingUnit createUnit(List<Token> tokens) {
        SingUnit unit = new SingUnit();
        unit.setTokens(new ArrayList<>(tokens));
        unit.setText(joinText(tokens));
        unit.setSyllableCount(syllablesOf(tokens, 0, tokens.size()));
        unit.setDifficult(tokens.stream().anyMatch(Token::isDifficult));
        return unit;
    }

    /**
     * 重建单元文本：日语、韩语直接拼接；英语在词之间补空格，标点前不加空格。
     */
    private String joinText(List<Token> tokens) {
        StringBuilder text = new StringBuilder();

        for (Token token : tokens) {
            String piece = token.getText() == null ? "" : token.getText();
            if (piece.isEmpty()) {
                continue;
            }
            if (spaceSeparated && !isPunctuation(token) && text.length() > 0) {
                text.append(' ');
            }
            text.append(piece);
        }
        return text.toString();
    }
}