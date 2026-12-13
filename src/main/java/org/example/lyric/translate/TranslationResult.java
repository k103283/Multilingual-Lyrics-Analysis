
package org.example.lyric.translate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一次翻译的结果：与输入行一一对应的译文，以及降级警告（组员 C）。
 *
 * <p>译文缺失时对应位置为空串，界面据此显示“译文暂缺”；warnings 记录未启用、
 * 接口失败、批量回退等说明，随 SongDocument 一起返回。</p>
 */
public record TranslationResult(List<String> translations, List<String> warnings) {

    public TranslationResult {
        translations = translations == null
                ? Collections.emptyList()
                : List.copyOf(translations);
        warnings = warnings == null
                ? Collections.emptyList()
                : List.copyOf(warnings);
    }

    /**
     * 生成 count 行空译文，并附带一条警告。
     */
    public static TranslationResult unavailable(int count, String warning) {
        List<String> empty = new ArrayList<>(Math.max(count, 0));
        for (int i = 0; i < count; i++) {
            empty.add("");
        }
        return new TranslationResult(empty, List.of(warning));
    }
}
