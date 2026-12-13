
package org.example.lyric.translate;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 翻译模块配置（组员 C）。
 *
 * <p>对应 application.properties 中的 {@code app.translation.*}。默认关闭，避免
 * 没有密钥时每次分析都发起网络请求；配置百度翻译的 APP ID 与密钥后打开开关即可。</p>
 */
@Component
@ConfigurationProperties(prefix = "app.translation")
public class TranslationProperties {

    // 是否启用翻译；关闭时流水线只输出原文与读音
    private boolean enabled = false;

    // 百度翻译开放平台的应用标识
    private String appId = "";

    // 百度翻译开放平台的密钥
    private String secretKey = "";

    // 接口地址
    private String endpoint = "https://fanyi-api.baidu.com/api/trans/vip/translate";

    // 目标语言，固定为中文
    private String targetLang = "zh";

    // 单次 HTTP 请求超时（毫秒）
    private int timeoutMs = 5000;

    // SQLite 译文缓存文件路径
    private String cachePath = "data/translation-cache.db";

    // 是否启用进程内 Caffeine 缓存
    private boolean memoryCacheEnabled = true;

    // 进程内缓存的最大条目数
    private long memoryCacheSize = 10_000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId == null ? "" : appId.trim();
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey == null ? "" : secretKey.trim();
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getTargetLang() {
        return targetLang;
    }

    public void setTargetLang(String targetLang) {
        this.targetLang = targetLang;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public String getCachePath() {
        return cachePath;
    }

    public void setCachePath(String cachePath) {
        this.cachePath = cachePath;
    }

    public boolean isMemoryCacheEnabled() {
        return memoryCacheEnabled;
    }

    public void setMemoryCacheEnabled(boolean memoryCacheEnabled) {
        this.memoryCacheEnabled = memoryCacheEnabled;
    }

    public long getMemoryCacheSize() {
        return memoryCacheSize;
    }

    public void setMemoryCacheSize(long memoryCacheSize) {
        this.memoryCacheSize = memoryCacheSize;
    }
}
