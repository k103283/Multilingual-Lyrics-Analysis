
package org.example.lyric.english;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 英语歌词分词器（组员 C）。
 *
 * <p>与空格分词不同，歌词里的英语需要保留撇号（don't、y'all、'cause）与连字符
 * （close-up），否则后续词典查询会把一个词拆成几段。这里用正则做“词 + 标点”
 * 的切分，并记录每个词在本行原文中的起止下标，供界面高亮与对齐使用。</p>
 */
public class EnglishTokenizer {

    // 顺序有意义：先匹配带前导撇号的缩写（'cause、'em、'n'），再匹配普通词
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "'[A-Za-z]+(?:'[A-Za-z]+)*'?"
                    + "|[A-Za-z]+(?:'[A-Za-z]+)*(?:-[A-Za-z]+(?:'[A-Za-z]+)*)*"
                    + "|\\d+(?:[.,]\\d+)*"
                    + "|[^\\sA-Za-z0-9']"
    );

    private static final Pattern NUMBER_PATTERN = Pattern.compile("^\\d+(?:[.,]\\d+)*$");

    /**
     * 切分一行歌词。
     *
     * @param line 原始歌词行
     * @return 按出现顺序排列的词与标点
     */
    public List<EnglishTokenSpan> tokenize(String line) {
        List<EnglishTokenSpan> result = new ArrayList<>();
        if (line == null || line.isBlank()) {
            return result;
        }

        // 弯引号与全角撇号统一成直撇号后再匹配；替换是一对一的，因此下标不变
        String normalized = line
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u02BC', '\'')
                .replace('\u0060', '\'')
                .replace('\u00B4', '\'');

        Matcher matcher = TOKEN_PATTERN.matcher(normalized);
        while (matcher.find()) {
            String text = matcher.group();
            int start = matcher.start();
            int end = matcher.end();

            boolean number = NUMBER_PATTERN.matcher(text).matches();
            // 标点只可能是单个字符；'cause、'em 这类带前导撇号的词仍算单词
            boolean punctuation = text.length() == 1
                    && !Character.isLetterOrDigit(text.charAt(0))
                    && text.charAt(0) != '\'';

            result.add(new EnglishTokenSpan(text, start, end, punctuation, number));
        }
        return result;
    }

    /**
     * 一个词或标点在行内的位置。
     */
    public record EnglishTokenSpan(
            String text,
            int start,
            int end,
            boolean punctuation,
            boolean number) {

        public boolean isWord() {
            return !punctuation;
        }
    }
}
