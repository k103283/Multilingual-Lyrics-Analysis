
package org.example.lyric.korean;

import org.example.lyric.model.LyricLine;
import org.example.lyric.model.SingUnit;
import org.example.lyric.model.Token;
import org.example.lyric.processor.LanguageProcessor;
import org.springframework.stereotype.Component;

import kr.co.shineware.nlp.komoran.core.Komoran;
import kr.co.shineware.nlp.komoran.constant.DEFAULT_MODEL;
import kr.co.shineware.nlp.komoran.model.KomoranResult;

import java.util.ArrayList;
import java.util.List;

@Component
public class KoreanLanguageProcessor implements LanguageProcessor {

    private final Komoran komoran;
    private final KoreanRomanizer romanizer;
    private final KoreanSoundChange soundChange;

    public KoreanLanguageProcessor() {
        this.komoran = new Komoran(DEFAULT_MODEL.LIGHT);
        this.romanizer = new KoreanRomanizer();
        this.soundChange = new KoreanSoundChange();
    }

    @Override
    public String getLanguageCode() {
        return "ko";
    }

    @Override
    public LyricLine processLine(String lyric) {
        LyricLine line = new LyricLine();
        line.setOriginalText(lyric);

        KomoranResult result = komoran.analyze(lyric);
        List<Token> tokens = new ArrayList<>();

        for (kr.co.shineware.nlp.komoran.model.Token item : result.getTokenList()) {
            Token token = new Token();
            token.setText(item.getMorph());
            token.setPartOfSpeech(item.getPos());

            String pronunciation = item.getMorph();
            pronunciation = soundChange.applyHieutDeletion(pronunciation);
            pronunciation = soundChange.applyLiaison(pronunciation);
            pronunciation = soundChange.applyNasalization(pronunciation);
            pronunciation = soundChange.applyTensification(pronunciation);
            pronunciation = soundChange.applyAspiration(pronunciation);

            token.setPronunciation(romanizer.romanize(pronunciation));
            // 标记较长的普通名词、专有名词为疑难词
            String pos = item.getPos();
            boolean difficult =
                    (pos.equals("NNG") || pos.equals("NNP"))
                            && item.getMorph().length() >= 2;

            token.setDifficult(difficult);
            tokens.add(token);
        }
// 处理 하 + 아 → 해 的缩略形式
        for (int i = 0; i < tokens.size() - 1; i++) {
            if (tokens.get(i).getText().equals("하")
                    && tokens.get(i + 1).getText().equals("아")) {

                Token merged = new Token();
                merged.setText("해");
                merged.setPartOfSpeech("XSV+EC");
                merged.setPronunciation("hae");
                merged.setDifficult(false);

                tokens.set(i, merged);
                tokens.remove(i + 1);
            }
        }

        // 将疑难词加入整首歌词的词汇表，供后续汇总使用
        line.setTokens(tokens);
        line.setSingUnits(splitIntoSingUnits(tokens));

        return line;
    }


    @Override
    public List<SingUnit> splitIntoSingUnits(List<Token> tokens) {
        List<SingUnit> units = new ArrayList<>();

        List<Token> currentTokens = new ArrayList<>();
        int currentSyllables = 0;

        for (Token token : tokens) {
            int syllables = token.getText()
                    .replaceAll("[^가-힣]", "").length();

            // 当前单元已有内容，且加入新词后超过4个音节
            if (!currentTokens.isEmpty()
                    && currentSyllables + syllables > 4) {
                units.add(createSingUnit(
                        units.size() + 1,
                        currentTokens,
                        currentSyllables
                ));

                currentTokens = new ArrayList<>();
                currentSyllables = 0;
            }

            currentTokens.add(token);
            currentSyllables += syllables;
        }

        // 保存最后一个单元
        if (!currentTokens.isEmpty()) {
            units.add(createSingUnit(
                    units.size() + 1,
                    currentTokens,
                    currentSyllables
            ));
        }

        return units;
    }

    private SingUnit createSingUnit(
            int number,
            List<Token> tokens,
            int syllables) {

        SingUnit unit = new SingUnit();
        unit.setUnitNumber(number);
        unit.setTokens(new ArrayList<>(tokens));
        unit.setText(
                tokens.stream()
                        .map(Token::getText)
                        .reduce("", String::concat)
        );
        unit.setSyllableCount(syllables);
        unit.setDifficult(
                tokens.stream().anyMatch(Token::isDifficult)
        );

        return unit;
    }

}
