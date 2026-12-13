
package org.example.lyric.translate;

import java.util.Map;
import java.util.Optional;

/**
 * 译文缓存接口（组员 C）。
 *
 * <p>以“语种 + 原文”为键保存译文，重复分析同一首歌时不再消耗翻译接口额度。</p>
 */
public interface TranslationCache {

    /**
     * 查询缓存；未命中时返回空。
     */
    Optional<String> get(String languageCode, String source);

    /**
     * 写入单条译文。
     */
    void put(String languageCode, String source, String translated);

    /**
     * 批量写入译文。
     */
    void putAll(String languageCode, Map<String, String> entries);

    /**
     * 缓存条目数，用于测试与监控。
     */
    int size();
}
