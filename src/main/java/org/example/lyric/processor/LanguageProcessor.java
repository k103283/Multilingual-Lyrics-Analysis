
package org.example.lyric.processor;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;

import java.util.List;

/**
 * 统一语言处理接口。
 * 日语、韩语、英语模块均通过此接口接入系统。
 */
public interface LanguageProcessor {

    // 获取语言代码，例如 ja、ko、en
    String getLanguageCode();

    // 分析歌词行，生成词语、词性和读音
    LyricLine processLine(String lyric);

    // 将词语切分为适合演唱的单元
    List<SingUnit> splitIntoSingUnits(List<Token> tokens);
}
