package org.example.lyric.japanese;

import org.apache.lucene.analysis.ja.JapaneseTokenizer;
import org.apache.lucene.analysis.ja.tokenattributes.BaseFormAttribute;
import org.apache.lucene.analysis.ja.tokenattributes.PartOfSpeechAttribute;
import org.apache.lucene.analysis.ja.tokenattributes.ReadingAttribute;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.analysis.tokenattributes.OffsetAttribute;
import org.example.lyric.core.SingUnitSplitter;
import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.example.lyric.processor.LanguageProcessor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 日语歌词处理插件（组员 B）。
 *
 * <p>处理流程对应设计文档 4.2 节：</p>
 *
 * <ol>
 *   <li><b>分词与读音</b>：用 Lucene Kuromoji（IPADic）对无空格文本做最短路径分词，
 *       同时通过 ReadingAttribute 取得词典标注的片假名读音；</li>
 *   <li><b>片假名转平假名</b>：按 0x60 码位偏移逐字符平移，得到振假名；</li>
 *   <li><b>平假名转罗马字</b>：赫本式映射，并处理助词、拗音、促音、拨音、长音五类规则；</li>
 *   <li><b>演唱单元切分</b>：12 至 16 个音拍，优先在 は、が、の、を 等助词后换气。</li>
 * </ol>
 *
 * <p>Token.pronunciation 采用「振假名 romaji」格式，例如 {@code きょう kyou}，
 * 界面按空格拆成两段显示；标点与无法注音的符号该字段为空串。</p>
 */
@Component
public class JapaneseLanguageProcessor implements LanguageProcessor {

    /** 含汉字的词：零基础学习者最不会读的一类 */
    public static final String FLAG_KANJI = "汉字";

    /** 片假名外来语 */
    public static final String FLAG_LOANWORD = "外来语";

    /** 词典读音与实际发音不同（如助词 は 读 wa、遠く 读 tooku） */
    public static final String FLAG_SPECIAL_READING = "特殊读音";

    /** 词典未给出读音，罗马字由表层文字推测 */
    public static final String FLAG_NO_READING = "读音缺失";

    /** 标点符号 */
    public static final String FLAG_PUNCTUATION = "标点";

    /** 促音，用于修复 Kuromoji 把「まっちゃ」切成「まっ」+「ちゃ」的情况 */
    private static final String SOKUON = "っ";

    private static final String POS_PUNCTUATION = "記号";

    private static final String POS_PARTICLE = "助詞";

    private final JapaneseTokenizer tokenizer;

    private final CharTermAttribute termAttribute;

    private final OffsetAttribute offsetAttribute;

    private final PartOfSpeechAttribute partOfSpeechAttribute;

    private final ReadingAttribute readingAttribute;

    private final BaseFormAttribute baseFormAttribute;

    private final JapaneseKanaConverter kanaConverter = new JapaneseKanaConverter();

    private final JapaneseRomajiConverter romajiConverter = new JapaneseRomajiConverter();

    private final SingUnitSplitter splitter;

    public JapaneseLanguageProcessor() {
        // discardPunctuation=false：保留标点，供切分阶段做粗切
        this.tokenizer = new JapaneseTokenizer(null, false, JapaneseTokenizer.Mode.NORMAL);
        this.termAttribute = tokenizer.addAttribute(CharTermAttribute.class);
        this.offsetAttribute = tokenizer.addAttribute(OffsetAttribute.class);
        this.partOfSpeechAttribute = tokenizer.addAttribute(PartOfSpeechAttribute.class);
        this.readingAttribute = tokenizer.addAttribute(ReadingAttribute.class);
        this.baseFormAttribute = tokenizer.addAttribute(BaseFormAttribute.class);

        this.splitter = SingUnitSplitter.forJapanese(
                token -> JapaneseMoraCounter.countPronunciation(token.getPronunciation()),
                token -> POS_PUNCTUATION.equals(token.getPartOfSpeech()));
    }

    @Override
    public String getLanguageCode() {
        return "ja";
    }

    @Override
    public LyricLine processLine(String lyric) {
        LyricLine line = new LyricLine();
        line.setOriginalText(lyric);

        if (lyric == null || lyric.isBlank()) {
            line.setTokens(new ArrayList<>());
            line.setSingUnits(new ArrayList<>());
            return line;
        }

        List<Token> tokens = analyze(lyric);
        line.setTokens(tokens);
        line.setSingUnits(splitter.split(tokens));
        return line;
    }

    @Override
    public List<SingUnit> splitIntoSingUnits(List<Token> tokens) {
        return splitter.split(tokens);
    }

    /**
     * 调用 Kuromoji 完成分词、词性与读音提取，再修复促音跨词的情况并组装 Token。
     * JapaneseTokenizer 内部持有词典与状态，不能并发使用，这里加锁复用。
     */
    private List<Token> analyze(String text) {
        List<Morpheme> morphemes = new ArrayList<>();

        synchronized (tokenizer) {
            try {
                tokenizer.setReader(new StringReader(text));
                tokenizer.reset();
                while (tokenizer.incrementToken()) {
                    morphemes.add(new Morpheme(
                            termAttribute.toString(),
                            normalizePartOfSpeech(partOfSpeechAttribute.getPartOfSpeech()),
                            readingAttribute.getReading(),
                            readingAttribute.getPronunciation(),
                            baseFormAttribute.getBaseForm(),
                            offsetAttribute.startOffset(),
                            offsetAttribute.endOffset()));
                }
                tokenizer.end();
            } catch (IOException e) {
                throw new UncheckedIOException("日语分词失败：" + text, e);
            } finally {
                // TokenStream 复用约定：下一次 setReader 之前必须先 close
                try {
                    tokenizer.close();
                } catch (IOException ignored) {
                    // close 失败不影响本次结果
                }
            }
        }

        List<Token> tokens = new ArrayList<>(morphemes.size());
        for (Morpheme morpheme : mergeTrailingSokuon(morphemes)) {
            tokens.add(toToken(morpheme));
        }
        return tokens;
    }

    /**
     * Kuromoji 会把「まっちゃ」切成「まっ」+「ちゃ」，促音落在前一个词的末尾，
     * 单独注音就会变成 ma + cha。这里把「以 っ 结尾的两字短词」与后一个词合并，
     * 才能得到 matcha。合并后词性以后一个词为准（まっちゃ → 名詞）。
     */
    private List<Morpheme> mergeTrailingSokuon(List<Morpheme> morphemes) {
        List<Morpheme> merged = new ArrayList<>(morphemes.size());

        for (int i = 0; i < morphemes.size(); i++) {
            Morpheme current = morphemes.get(i);

            boolean canMerge = current.surface().endsWith(SOKUON)
                    && current.surface().length() <= 2
                    && i + 1 < morphemes.size()
                    && !POS_PUNCTUATION.equals(morphemes.get(i + 1).partOfSpeech());

            if (!canMerge) {
                merged.add(current);
                continue;
            }

            Morpheme next = morphemes.get(i + 1);
            String surface = current.surface() + next.surface();
            String reading = current.reading() == null || next.reading() == null
                    ? null
                    : current.reading() + next.reading();
            String pronunciation = current.pronunciation() == null || next.pronunciation() == null
                    ? null
                    : current.pronunciation() + next.pronunciation();

            merged.add(new Morpheme(surface, next.partOfSpeech(), reading, pronunciation,
                    next.lemma(), current.start(), next.end()));
            i++;
        }

        return merged;
    }

    private Token toToken(Morpheme morpheme) {
        Token token = new Token();
        token.setText(morpheme.surface());
        token.setLemma(morpheme.lemma() == null || morpheme.lemma().isBlank()
                ? morpheme.surface() : morpheme.lemma());
        token.setPartOfSpeech(morpheme.partOfSpeech());
        token.setStart(morpheme.start());
        token.setEnd(morpheme.end());

        // 标点、空白、符号：不注音，也不参与演唱单元的音拍统计
        if (isPunctuation(morpheme)) {
            token.setPronunciation("");
            token.addFlag(FLAG_PUNCTUATION);
            return token;
        }

        // 振假名优先取 Reading（とうく、は、へ），保证和学习者查到的词典读音一致；
        // 助词 は/へ/を 的实际读音在罗马字阶段按词性单独处理
        String source = firstNonBlank(morpheme.reading(), morpheme.pronunciation(), morpheme.surface());
        String hiragana = kanaConverter.toHiragana(source);
        String romaji = romajiConverter.toRomaji(hiragana, morpheme.surface(), morpheme.partOfSpeech());
        token.setPronunciation(romaji.isEmpty() ? hiragana : hiragana + " " + romaji);

        if (morpheme.reading() == null && morpheme.pronunciation() == null) {
            token.addFlag(FLAG_NO_READING);
        }
        if (morpheme.reading() != null && morpheme.pronunciation() != null
                && !morpheme.reading().equals(morpheme.pronunciation())) {
            token.addFlag(FLAG_SPECIAL_READING);
        }

        boolean kanji = kanaConverter.containsKanji(morpheme.surface());
        boolean loanword = kanaConverter.containsKatakana(morpheme.surface());
        if (kanji) {
            token.addFlag(FLAG_KANJI);
        }
        if (loanword) {
            token.addFlag(FLAG_LOANWORD);
        }

        // 疑难词：含汉字的实词（零基础最不会读）、片假名外来语、读音缺失的词
        boolean difficult = kanji
                || (loanword && morpheme.surface().length() >= 2)
                || token.hasFlag(FLAG_NO_READING);
        token.setDifficult(difficult);

        return token;
    }

    private boolean isPunctuation(Morpheme morpheme) {
        if (POS_PUNCTUATION.equals(morpheme.partOfSpeech())) {
            return true;
        }
        String surface = morpheme.surface();
        return !kanaConverter.containsKana(surface) && !kanaConverter.containsKanji(surface);
    }

    /**
     * Kuromoji 返回的词性是层次化的（名詞-固有名詞-地域-一般 或 名詞,固有名詞,...），
     * 这里统一取第一级，输出「名詞」「動詞」「助詞」这类学习者看得懂的大类。
     */
    private String normalizePartOfSpeech(String raw) {
        if (raw == null || raw.isBlank()) {
            return "UNKNOWN";
        }
        String first = raw.split("[-,\uFF0C]", 2)[0].trim();
        if (first.isEmpty()) {
            return "UNKNOWN";
        }
        switch (first) {
            case "接頭詞":
                return "接頭辞";
            case "フィラー":
                return "感動詞";
            default:
                return first;
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    /**
     * Kuromoji 输出的一个形态素原始信息。
     */
    private record Morpheme(
            String surface,
            String partOfSpeech,
            String reading,
            String pronunciation,
            String lemma,
            int start,
            int end) {
    }
}