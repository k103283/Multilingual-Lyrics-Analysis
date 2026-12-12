
package org.example.lyric.korean;

public class KoreanSoundChange {


    // 基础连音化
    public String applyLiaison(String text) {
        if (text == null || text.length() < 2) {
            return text == null ? "" : text;
        }

        StringBuilder result = new StringBuilder(text);

        for (int i = 0; i < result.length() - 1; i++) {
            char current = result.charAt(i);
            char next = result.charAt(i + 1);

            if (!isHangul(current) || !isHangul(next)) {
                continue;
            }

            int currentCode = current - 0xAC00;
            int nextCode = next - 0xAC00;

            int finalIndex = currentCode % 28;
            int initialIndex = nextCode / (21 * 28);

            if (finalIndex == 0 || initialIndex != 11) {
                continue;
            }

            // 将前一音节终声转换为后一音节初声
            int newInitial = switch (finalIndex) {
                case 1, 2, 3, 24 -> 0;  // ㄱ类
                case 4, 5, 6 -> 2;      // ㄴ类
                case 8, 9, 10, 11, 12, 13, 14, 15, 16 -> 5; // ㄹ类
                case 17, 18, 26 -> 7;   // ㅂ类
                case 21 -> 11;          // ㅇ
                default -> -1;
            };

            if (newInitial == -1) {
                continue;
            }

            int newCurrent = currentCode - finalIndex;
            int newNext = nextCode - initialIndex * 21 * 28
                    + newInitial * 21 * 28;

            result.setCharAt(i, (char) (newCurrent + 0xAC00));
            result.setCharAt(i + 1, (char) (newNext + 0xAC00));
        }

        return result.toString();
    }

    // 基础鼻音化
    public String applyNasalization(String text) {
        if (text == null || text.length() < 2) {
            return text == null ? "" : text;
        }

        StringBuilder result = new StringBuilder(text);

        for (int i = 0; i < result.length() - 1; i++) {
            char current = result.charAt(i);
            char next = result.charAt(i + 1);

            if (!isHangul(current) || !isHangul(next)) {
                continue;
            }

            int currentCode = current - 0xAC00;
            int nextCode = next - 0xAC00;

            int finalIndex = currentCode % 28;
            int initialIndex = nextCode / (21 * 28);

            // 后一个音节以 ㄴ 或 ㅁ 开头
            if (initialIndex != 2 && initialIndex != 6) {
                continue;
            }

            int newFinal = finalIndex;

            // ㄱ、ㄲ、ㅋ类终声 -> ㅇ
            if (finalIndex == 1 || finalIndex == 2 || finalIndex == 24) {
                newFinal = 21;
            }
            // ㄷ、ㅅ、ㅆ、ㅈ、ㅊ、ㅌ、ㅎ类终声 -> ㄴ
            else if (finalIndex == 7 || finalIndex == 19
                    || finalIndex == 20 || finalIndex == 22
                    || finalIndex == 23 || finalIndex == 25
                    || finalIndex == 27) {
                newFinal = 4;
            }
            // ㅂ、ㅍ类终声 -> ㅁ
            else if (finalIndex == 17 || finalIndex == 26) {
                newFinal = 16;
            }

            if (newFinal != finalIndex) {
                int newCurrent = currentCode - finalIndex + newFinal;
                result.setCharAt(i, (char) (newCurrent + 0xAC00));
            }
        }

        return result.toString();
    }

    private boolean isHangul(char ch) {
        return ch >= 0xAC00 && ch <= 0xD7A3;
    }

    // 基础紧音化
    public String applyTensification(String text) {
        if (text == null || text.length() < 2) {
            return text == null ? "" : text;
        }

        StringBuilder result = new StringBuilder(text);

        for (int i = 0; i < result.length() - 1; i++) {
            char current = result.charAt(i);
            char next = result.charAt(i + 1);

            if (!isHangul(current) || !isHangul(next)) {
                continue;
            }

            int currentCode = current - 0xAC00;
            int nextCode = next - 0xAC00;

            int finalIndex = currentCode % 28;
            int initialIndex = nextCode / (21 * 28);

            boolean hasRelevantFinal =
                    finalIndex == 1 || finalIndex == 2
                            || finalIndex == 7 || finalIndex == 17
                            || finalIndex == 19 || finalIndex == 20
                            || finalIndex == 22 || finalIndex == 23
                            || finalIndex == 24 || finalIndex == 25
                            || finalIndex == 26 || finalIndex == 27;

            if (!hasRelevantFinal) {
                continue;
            }

            int newInitial = switch (initialIndex) {
                case 0 -> 1;   // ㄱ -> ㄲ
                case 3 -> 4;   // ㄷ -> ㄸ
                case 7 -> 8;   // ㅂ -> ㅃ
                case 9 -> 10;  // ㅅ -> ㅆ
                case 12 -> 13; // ㅈ -> ㅉ
                default -> initialIndex;
            };

            if (newInitial != initialIndex) {
                int newNext = nextCode
                        + (newInitial - initialIndex) * 21 * 28;

                result.setCharAt(i + 1, (char) (newNext + 0xAC00));
            }
        }

        return result.toString();
    }

    // 基础送气音化
    public String applyAspiration(String text) {
        if (text == null || text.length() < 2) {
            return text == null ? "" : text;
        }

        StringBuilder result = new StringBuilder(text);

        for (int i = 0; i < result.length() - 1; i++) {
            char current = result.charAt(i);
            char next = result.charAt(i + 1);

            if (!isHangul(current) || !isHangul(next)) {
                continue;
            }

            int currentCode = current - 0xAC00;
            int nextCode = next - 0xAC00;

            int finalIndex = currentCode % 28;
            int initialIndex = nextCode / (21 * 28);

            int aspiratedInitial = -1;

            // 前一音节终声与后一音节ㅎ结合
            if (initialIndex == 18) {
                if (finalIndex == 1 || finalIndex == 2
                        || finalIndex == 24) {
                    aspiratedInitial = 15; // ㅋ
                } else if (finalIndex == 7 || finalIndex == 19
                        || finalIndex == 20 || finalIndex == 22
                        || finalIndex == 23 || finalIndex == 25
                        || finalIndex == 27) {
                    aspiratedInitial = 16; // ㅌ
                } else if (finalIndex == 17 || finalIndex == 26) {
                    aspiratedInitial = 17; // ㅍ
                }
            }

            // 前一音节ㅎ终声与后一音节ㄱ、ㄷ、ㅂ、ㅈ结合
            else if (finalIndex == 27) {
                switch (initialIndex) {
                    case 0 -> aspiratedInitial = 15;  // ㄱ -> ㅋ
                    case 3 -> aspiratedInitial = 16;  // ㄷ -> ㅌ
                    case 7 -> aspiratedInitial = 17;  // ㅂ -> ㅍ
                    case 12 -> aspiratedInitial = 14; // ㅈ -> ㅊ
                }
            }

            if (aspiratedInitial != -1) {
                int newCurrent = currentCode - finalIndex;
                int newNext = nextCode
                        + (aspiratedInitial - initialIndex) * 21 * 28;

                result.setCharAt(i, (char) (newCurrent + 0xAC00));
                result.setCharAt(i + 1, (char) (newNext + 0xAC00));
            }
        }

        return result.toString();
    }

    // ㅎ脱落：ㅎ终声后接ㅇ初声的元音音节时，ㅎ脱落
    public String applyHieutDeletion(String text) {
        if (text == null || text.length() < 2) {
            return text == null ? "" : text;
        }

        StringBuilder result = new StringBuilder(text);

        for (int i = 0; i < result.length() - 1; i++) {
            char current = result.charAt(i);
            char next = result.charAt(i + 1);

            if (!isHangul(current) || !isHangul(next)) {
                continue;
            }

            int currentCode = current - 0xAC00;
            int nextCode = next - 0xAC00;

            int finalIndex = currentCode % 28;
            int initialIndex = nextCode / (21 * 28);

            if (finalIndex == 27 && initialIndex == 11) {
                int newCurrent = currentCode - 27;

                result.setCharAt(i, (char) (newCurrent + 0xAC00));
            }
        }

        return result.toString();
    }


}
