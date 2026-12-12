
package org.example.lyric.core;
import org.springframework.stereotype.Component;
/**
 * 基于字符范围的简单语种识别器。
 * 支持日语、韩语和英语。
 */
@Component
public class LanguageDetector {

    /**
     * 检测歌词语种。
     * 如果传入了用户选择的语种，则优先使用用户选择。
     */
    public String detect(String lyrics, String preferredLanguage) {

        if (preferredLanguage != null && !preferredLanguage.isBlank()) {
            return preferredLanguage.toLowerCase();
        }

        if (lyrics == null || lyrics.isBlank()) {
            throw new IllegalArgumentException("歌词内容不能为空");
        }

        int koreanCount = 0;
        int japaneseCount = 0;
        int englishCount = 0;

        for (char c : lyrics.toCharArray()) {

            // 韩文音节及字母
            if ((c >= '\uAC00' && c <= '\uD7A3')
                    || (c >= '\u1100' && c <= '\u11FF')) {
                koreanCount++;
            }

            // 日文平假名、片假名
            else if ((c >= '\u3040' && c <= '\u30FF')) {
                japaneseCount++;
            }

            // 英文字母
            else if ((c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')) {
                englishCount++;
            }
        }

        if (koreanCount == 0 && japaneseCount == 0 && englishCount == 0) {
            throw new IllegalArgumentException("无法识别歌词语种");
        }

        if (koreanCount >= japaneseCount && koreanCount >= englishCount) {
            return "ko";
        }

        if (japaneseCount >= englishCount) {
            return "ja";
        }

        return "en";
    }
}
