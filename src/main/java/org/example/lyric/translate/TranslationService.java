
package org.example.lyric.translate;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 逐行翻译服务（组员 C）。
 *
 * <p>职责对应设计文档 4.6 节：先查进程内 Caffeine 缓存与 SQLite 持久缓存，未命中
 * 的行按批提交给翻译接口；批量返回行数不一致时退回逐行请求；接口异常、额度耗尽
 * 或未配置密钥时只记录警告并输出空译文，保证读音部分仍可使用。所有译文以
 * “语种 + 原文”为键写回缓存，重复分析同一首歌不再消耗接口额度。</p>
 */
@Service
public class TranslationService {

    private static final Logger log = LoggerFactory.getLogger(TranslationService.class);

    // 百度翻译单次请求上限 6000 字节，留出表单其他字段的余量
    private static final int MAX_BATCH_BYTES = 4500;

    private static final String CACHE_SEPARATOR = "\u0001";

    private final TranslationProvider provider;

    private final TranslationCache cache;

    private final TranslationProperties properties;

    private final Cache<String, String> memoryCache;

    public TranslationService(TranslationProvider provider,
                              TranslationCache cache,
                              TranslationProperties properties) {
        this.provider = provider;
        this.cache = cache;
        this.properties = properties;

        if (properties.isMemoryCacheEnabled()) {
            this.memoryCache = Caffeine.newBuilder()
                    .maximumSize(properties.getMemoryCacheSize())
                    .expireAfterAccess(Duration.ofHours(6))
                    .build();
        } else {
            this.memoryCache = null;
        }
    }

    /**
     * 不进行任何翻译的实例，供直接构造流水线的单元测试使用。
     */
    public static TranslationService disabled() {
        TranslationProperties properties = new TranslationProperties();
        properties.setEnabled(false);
        return new TranslationService(new NoopProvider(), new NoopCache(), properties);
    }

    /**
     * 翻译多行歌词。
     *
     * @param sources      每行原文，顺序与界面一致
     * @param languageCode 系统内部语种代码
     * @return 与输入等长的译文与降级警告
     */
    public TranslationResult translate(List<String> sources, String languageCode) {
        int size = sources == null ? 0 : sources.size();
        if (size == 0) {
            return new TranslationResult(List.of(), List.of());
        }

        if (!properties.isEnabled()) {
            return TranslationResult.unavailable(
                    size, "翻译功能未启用（app.translation.enabled=false），译文暂缺");
        }

        if (provider instanceof BaiduTranslationProvider
                && (properties.getAppId().isBlank()
                || properties.getSecretKey().isBlank())) {
            return TranslationResult.unavailable(
                    size, "未配置百度翻译 appId / secretKey，译文暂缺");
        }

        String language = languageCode == null ? "" : languageCode.toLowerCase();
        List<String> translations = new ArrayList<>(
                Collections.nCopies(size, ""));
        Set<String> warnings = new LinkedHashSet<>();

        // 去重后按原文缓存，避免同一句重复调用接口
        Map<String, Integer> slotOf = new LinkedHashMap<>();
        List<String> uniqueSources = new ArrayList<>();
        for (String source : sources) {
            if (source == null || source.isBlank()) {
                continue;
            }
            if (!slotOf.containsKey(source)) {
                slotOf.put(source, uniqueSources.size());
                uniqueSources.add(source);
            }
        }

        Map<String, String> resolved = new HashMap<>();
        List<String> misses = new ArrayList<>();

        for (String source : uniqueSources) {
            String memoryKey = cacheKey(language, source);
            String memoryHit = memoryCache == null ? null : memoryCache.getIfPresent(memoryKey);
            if (memoryHit != null) {
                resolved.put(source, memoryHit);
                continue;
            }
            Optional<String> persisted = cache.get(language, source);
            if (persisted.isPresent()) {
                resolved.put(source, persisted.get());
                if (memoryCache != null) {
                    memoryCache.put(memoryKey, persisted.get());
                }
            } else {
                misses.add(source);
            }
        }

        Map<String, String> fresh = new HashMap<>();
        for (List<String> chunk : chunkByBytes(misses)) {
            translateChunk(chunk, language, fresh, warnings);
        }

        if (!fresh.isEmpty()) {
            cache.putAll(language, fresh);
            if (memoryCache != null) {
                for (Map.Entry<String, String> entry : fresh.entrySet()) {
                    memoryCache.put(cacheKey(language, entry.getKey()), entry.getValue());
                }
            }
        }
        resolved.putAll(fresh);

        for (int i = 0; i < size; i++) {
            String source = sources.get(i);
            if (source == null || source.isBlank()) {
                continue;
            }
            translations.set(i, resolved.getOrDefault(source, ""));
        }

        if (uniqueSources.size() > resolved.size()) {
            warnings.add("有 " + (uniqueSources.size() - resolved.size())
                    + " 行未取得译文，界面显示“译文暂缺”");
        }

        return new TranslationResult(translations, List.copyOf(warnings));
    }

    /**
     * 翻译一个批次；失败时逐行重试，仍失败则保留空译文。
     */
    private void translateChunk(List<String> chunk,
                                String language,
                                Map<String, String> resolved,
                                Set<String> warnings) {
        if (chunk.isEmpty()) {
            return;
        }

        try {
            List<String> translated = provider.translateBatch(chunk, language);
            if (translated.size() != chunk.size()) {
                throw new TranslationException(
                        "批量译文行数不一致：输入 " + chunk.size()
                                + " 行，返回 " + translated.size() + " 行");
            }
            mergeResult(chunk, translated, resolved, warnings);
            return;
        } catch (TranslationException batchError) {
            log.warn("批量翻译失败，改为逐行请求：{}", batchError.getMessage());
            warnings.add("批量翻译失败，已改为逐行请求");
        }

        for (String source : chunk) {
            try {
                String translated = provider.translate(source, language);
                if (translated != null && !translated.isBlank()) {
                    resolved.put(source, translated);
                } else {
                    warnings.add("翻译接口返回空译文，部分行显示“译文暂缺”");
                }
            } catch (TranslationException e) {
                log.warn("翻译失败：{}", e.getMessage());
                warnings.add("翻译接口调用失败：" + e.getMessage() + "，译文暂缺");
            }
        }
    }

    private void mergeResult(List<String> sources,
                             List<String> translated,
                             Map<String, String> resolved,
                             Set<String> warnings) {
        for (int i = 0; i < sources.size(); i++) {
            String value = translated.get(i);
            if (value == null || value.isBlank()) {
                warnings.add("翻译接口返回空译文，部分行显示“译文暂缺”");
                continue;
            }
            resolved.put(sources.get(i), value);
        }
    }

    /**
     * 按 UTF-8 字节数分组，保证单次请求不超过接口限制。
     */
    private List<List<String>> chunkByBytes(List<String> texts) {
        List<List<String>> chunks = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int currentBytes = 0;

        for (String text : texts) {
            int bytes = text.getBytes(StandardCharsets.UTF_8).length + 1;
            if (!current.isEmpty() && currentBytes + bytes > MAX_BATCH_BYTES) {
                chunks.add(current);
                current = new ArrayList<>();
                currentBytes = 0;
            }
            current.add(text);
            currentBytes += bytes;
        }
        if (!current.isEmpty()) {
            chunks.add(current);
        }
        return chunks;
    }

    private String cacheKey(String language, String source) {
        return language + CACHE_SEPARATOR + source;
    }

    /**
     * 未启用翻译时使用的空实现。
     */
    private static final class NoopProvider implements TranslationProvider {

        @Override
        public String translate(String text, String languageCode)
                throws TranslationException {
            throw new TranslationException("翻译功能未启用");
        }
    }

    private static final class NoopCache implements TranslationCache {

        @Override
        public Optional<String> get(String languageCode, String source) {
            return Optional.empty();
        }

        @Override
        public void put(String languageCode, String source, String translated) {
            // 空实现
        }

        @Override
        public void putAll(String languageCode, Map<String, String> entries) {
            // 空实现
        }

        @Override
        public int size() {
            return 0;
        }
    }
}
