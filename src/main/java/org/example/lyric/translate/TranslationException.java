
package org.example.lyric.translate;

/**
 * 翻译接口调用异常（组员 C）。
 */
public class TranslationException extends Exception {

    public TranslationException(String message) {
        super(message);
    }

    public TranslationException(String message, Throwable cause) {
        super(message, cause);
    }
}
