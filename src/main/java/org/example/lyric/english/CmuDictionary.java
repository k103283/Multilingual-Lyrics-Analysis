
package org.example.lyric.english;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CMU 发音词典解析器（组员 C）。
 *
 * <p>词典文件为文本格式，每行形如：</p>
 * <pre>
 * hello HH AH0 L OW1
 * read R EH1 D
 * read(2) R IY1 D
 * </pre>
 * <p>同一个词的多个读音用 {@code (2)}、{@code (3)} 标号。这里把标号归并到同一个
 * 词条下，按文件顺序保存，默认取第一项，多音词交给
 * {@link EnglishHeteronymResolver} 依据上下文选择。词典共十三万余词条，加载时对
 * 音素字符串做池化，避免重复对象占用过多内存。</p>
 */
public class CmuDictionary {

    private static final Logger log = LoggerFactory.getLogger(CmuDictionary.class);

    private static final String DEFAULT_RESOURCE = "/cmudict.dict";

    private static final Pattern ALTERNATE_PATTERN =
            Pattern.compile("^(.+?)\\((\\d+)\\)$");

    private static volatile CmuDictionary sharedInstance;

    private final Map<String, List<List<String>>> entries;

    private final int wordCount;

    /**
     * 从 classpath 默认资源 {@code /cmudict.dict} 加载。
     */
    public CmuDictionary() {
        this(openDefaultResource());
    }

    /**
     * 从输入流加载，便于单元测试使用小词典。
     */
    public CmuDictionary(InputStream inputStream) {
        this.entries = new HashMap<>(200_000);
        int loaded = 0;
        if (inputStream != null) {
            loaded = load(inputStream);
        } else {
            log.error("CMU 词典资源不存在：{}，英语音标将全部走规则回退", DEFAULT_RESOURCE);
        }
        this.wordCount = loaded;
        log.info("CMU 词典加载完成：{} 个词条", loaded);
    }

    /**
     * 进程内共享的词典实例，避免每个处理器重复解析。
     */
    public static CmuDictionary shared() {
        CmuDictionary local = sharedInstance;
        if (local == null) {
            synchronized (CmuDictionary.class) {
                local = sharedInstance;
                if (local == null) {
                    local = new CmuDictionary();
                    sharedInstance = local;
                }
            }
        }
        return local;
    }

    private static InputStream openDefaultResource() {
        return CmuDictionary.class.getResourceAsStream(DEFAULT_RESOURCE);
    }

    private int load(InputStream inputStream) {
        Map<String, String> phonemePool = new HashMap<>();
        int loaded = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith(";;;")) {
                    continue;
                }

                int firstSpace = line.indexOf(' ');
                if (firstSpace <= 0) {
                    continue;
                }

                String head = line.substring(0, firstSpace).trim();
                String[] rawPhonemes = line.substring(firstSpace + 1).trim().split("\\s+");
                if (rawPhonemes.length == 0 || rawPhonemes[0].isEmpty()) {
                    continue;
                }

                String word = head;
                Matcher matcher = ALTERNATE_PATTERN.matcher(head);
                if (matcher.matches()) {
                    word = matcher.group(1);
                }

                List<String> phonemes = new ArrayList<>(rawPhonemes.length);
                for (String phoneme : rawPhonemes) {
                    phonemes.add(phonemePool.computeIfAbsent(phoneme, key -> key));
                }

                String key = word.toUpperCase(Locale.ROOT);
                entries.computeIfAbsent(key, k -> new ArrayList<>(2))
                        .add(Collections.unmodifiableList(phonemes));
                loaded++;
            }
        } catch (IOException e) {
            log.error("CMU 词典读取失败：{}", e.getMessage());
        }
        return loaded;
    }

    /**
     * 查询一个词的全部读音，按词典顺序返回；未收录时返回空列表。
     */
    public List<List<String>> lookup(String word) {
        String key = normalizeKey(word);
        if (key.isEmpty()) {
            return List.of();
        }
        List<List<String>> pronunciations = entries.get(key);
        return pronunciations == null ? List.of() : pronunciations;
    }

    /**
     * 判断词典是否收录该词。
     */
    public boolean contains(String word) {
        return !lookup(word).isEmpty();
    }

    /**
     * 已加载的词条数量。
     */
    public int size() {
        return wordCount;
    }

    /**
     * 词典键规范化：统一撇号、转大写、去掉首尾非字母字符。
     */
    public String normalizeKey(String word) {
        if (word == null) {
            return "";
        }
        String key = word.trim()
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u02BC', '\'')
                .replace('\u0060', '\'')
                .replace('\u00B4', '\'')
                .toUpperCase(Locale.ROOT);

        int start = 0;
        int end = key.length();
        while (start < end && !Character.isLetterOrDigit(key.charAt(start))
                && key.charAt(start) != '\'') {
            start++;
        }
        while (end > start && !Character.isLetterOrDigit(key.charAt(end - 1))
                && key.charAt(end - 1) != '\'') {
            end--;
        }
        return key.substring(start, end);
    }
}
