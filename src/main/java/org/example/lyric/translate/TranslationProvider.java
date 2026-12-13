
package org.example.lyric.translate;

import java.util.ArrayList;
import java.util.List;

/**
 * 翻译服务提供方接口（组员 C）。
 *
 * <p>主流程只依赖本接口，方便替换成其他翻译服务或在测试中注入假实现。</p>
 */
public interface TranslationProvider {

    /**
     * 翻译一段文本。
     *
     * @param text         原文（不含换行）
     * @param languageCode 系统内部语种代码：en、ja、ko
     */
    String translate(String text, String languageCode) throws TranslationException;

    /**
     * 批量翻译多行文本。默认逐行调用，具体实现可合并为一次请求。
     */
    default List<String> translateBatch(List<String> texts, String languageCode)
            throws TranslationException {
        List<String> results = new ArrayList<>(texts.size());
        for (String text : texts) {
            results.add(translate(text, languageCode));
        }
        return results;
    }
}
