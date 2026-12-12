
package org.example.lyric.demo;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.example.lyric.processor.LanguageProcessor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 示例语言插件。
 * 用于验证公共架构，不代表真实的语言分析能力。
 */
@Component
public class DemoLanguageProcessor implements LanguageProcessor {

    @Override
    public String getLanguageCode() {
        return "demo";
    }

    @Override
    public LyricLine processLine(String lyric) {
        LyricLine line = new LyricLine();
        line.setOriginalText(lyric);

        List<Token> tokens = new ArrayList<>();

        // 示例：暂时将整行歌词作为一个词语
        Token token = new Token();
        token.setText(lyric);
        token.setPartOfSpeech("UNKNOWN");
        token.setPronunciation("");
        token.setMeaning("");
        tokens.add(token);

        line.setTokens(tokens);
        line.setSingUnits(splitIntoSingUnits(tokens));

        return line;
    }

    @Override
    public List<SingUnit> splitIntoSingUnits(List<Token> tokens) {
        List<SingUnit> units = new ArrayList<>();

        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);

            SingUnit unit = new SingUnit();
            unit.setUnitNumber(i + 1);
            unit.setText(token.getText());
            unit.setTokens(List.of(token));
            unit.setSyllableCount(0);
            units.add(unit);
        }

        return units;
    }
}
