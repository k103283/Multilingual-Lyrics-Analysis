package org.example.lyric.controller;

import org.example.lyric.model.Token;

import java.util.ArrayList;
import java.util.List;

/**
 * 把一行原文渲染成带疑难词高亮的 HTML 片段。
 *
 * <p>按设计文档 3.4：疑难词在原文中高亮，鼠标悬停显示「处理说明」
 * （词性 / 标记 / 释义）。</p>
 *
 * <p>定位策略：优先使用 Token.start / end 下标；韩语分词器不提供下标，
 * 则按分词顺序在原文中顺序查找，找不到（例如被合并改写的词）就跳过。</p>
 */
final class LineHighlighter {

    private LineHighlighter() {
    }

    static String render(String original, List<Token> tokens) {

        if (original == null || original.isEmpty()) {
            return "";
        }
        if (tokens == null || tokens.isEmpty()) {
            return escape(original);
        }

        StringBuilder out = new StringBuilder(original.length() + 64);
        int cursor = 0;
        int limit = original.length();

        for (Token token : tokens) {

            String text = token.getText();
            if (text == null || text.isEmpty()) {
                continue;
            }

            int index = locate(original, token, cursor, limit);
            if (index < 0) {
                continue;
            }

            if (index > cursor) {
                out.append(escape(original.substring(cursor, index)));
            }

            if (token.isDifficult()) {
                out.append("<mark class=\"hot\" title=\"")
                        .append(escape(tooltip(token)))
                        .append("\">")
                        .append(escape(text))
                        .append("</mark>");
            } else {
                out.append(escape(text));
            }

            cursor = index + text.length();
        }

        if (cursor < limit) {
            out.append(escape(original.substring(cursor)));
        }

        return out.toString();
    }

    /** 优先用下标定位，没有下标就顺序查找 */
    private static int locate(String original, Token token, int cursor, int limit) {

        String text = token.getText();
        int start = token.getStart();
        int end = token.getEnd();

        if (start >= cursor && end > start && end <= limit && original.startsWith(text, start)) {
            return start;
        }
        return original.indexOf(text, cursor);
    }

    /** 悬停说明：词性 · 标记 · 释义 */
    private static String tooltip(Token token) {

        List<String> parts = new ArrayList<>(3);

        String pos = token.getPartOfSpeech();
        if (pos != null && !pos.isBlank() && !"UNKNOWN".equals(pos)) {
            parts.add(localizePos(pos.trim()));
        }

        List<String> flags = token.getFlags();
        if (flags != null && !flags.isEmpty()) {
            parts.add(String.join("、", flags));
        }

        String meaning = token.getMeaning();
        if (meaning != null && !meaning.isBlank()) {
            parts.add(meaning);
        }

        return parts.isEmpty() ? "疑难词" : String.join(" · ", parts);
    }

    /**
     * 把 KOMORAN 的词性码翻成学习者看得懂的中文；
     * 英语、日语处理器本身已给中文/可读词性，原样返回。
     */
    private static String localizePos(String pos) {
        return switch (pos) {
            case "NNG" -> "普通名词";
            case "NNP" -> "专有名词";
            case "NNB" -> "依存名词";
            case "NR" -> "数词";
            case "NP" -> "代词";
            case "VV" -> "动词";
            case "VA" -> "形容词";
            case "VX" -> "补助谓词";
            case "VCP" -> "指定词";
            case "VCN" -> "否定指定词";
            case "MM" -> "冠形词";
            case "MAG" -> "副词";
            case "MAJ" -> "连词";
            case "IC" -> "感叹词";
            case "JKS", "JKC", "JKG", "JKO", "JKB", "JKV", "JKQ", "JC" -> "助词";
            case "EP", "EF", "EC", "ETN", "ETM" -> "语尾";
            case "XPN" -> "前缀";
            case "XSN", "XSV", "XSA" -> "后缀";
            case "SL" -> "外文";
            case "SN" -> "数字";
            case "SH" -> "汉字";
            case "SF", "SP", "SS", "SE", "SW" -> "标点";
            default -> pos;
        };
    }

    private static String escape(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
