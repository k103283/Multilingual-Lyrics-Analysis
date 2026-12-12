
package org.example.lyric.core;
import org.springframework.stereotype.Component;
/**
 * 歌词清洗器：统一换行格式，清除多余空白。
 */
@Component
public class LyricCleaner {

    public String clean(String lyrics) {
        if (lyrics == null || lyrics.isBlank()) {
            return "";
        }

        // 统一换行符
        String result = lyrics.replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\uFEFF", "");

        // 清理每一行首尾空白
        String[] lines = result.split("\n", -1);
        StringBuilder cleaned = new StringBuilder();

        for (String line : lines) {
            cleaned.append(line.trim()).append("\n");
        }

        return cleaned.toString().trim();
    }
}
