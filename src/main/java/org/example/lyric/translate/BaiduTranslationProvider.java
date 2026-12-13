
package org.example.lyric.translate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * 百度翻译开放接口封装（组员 C）。
 *
 * <p>按“应用标识 + 查询串 + 随机盐 + 密钥”的规则计算 MD5 签名，通过 HTTP 表单
 * 提交。批量翻译时把多行用换行符拼成一次请求，返回后按行切分；若返回行数与输入
 * 不一致则抛出异常，由 {@link TranslationService} 退回逐行请求。</p>
 */
@Component
public class BaiduTranslationProvider implements TranslationProvider {

    private static final Logger log = LoggerFactory.getLogger(BaiduTranslationProvider.class);

    // 百度接口单次请求的查询串上限为 6000 字节，服务层会按此上限分组
    private static final String LINE_SEPARATOR = "\n";

    private final TranslationProperties properties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient;

    public BaiduTranslationProvider(TranslationProperties properties,
                                    ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getTimeoutMs()))
                .build();
    }

    @Override
    public String translate(String text, String languageCode) throws TranslationException {
        if (text == null || text.isBlank()) {
            return "";
        }

        String responseBody = request(text, languageCode);
        JsonNode root = parse(responseBody);
        JsonNode results = root.path("trans_result");
        if (!results.isArray() || results.isEmpty()) {
            throw new TranslationException("翻译接口未返回译文：" + responseBody);
        }

        StringBuilder translated = new StringBuilder();
        for (JsonNode item : results) {
            String dst = item.path("dst").asText("");
            if (translated.length() > 0) {
                translated.append(LINE_SEPARATOR);
            }
            translated.append(dst);
        }
        return translated.toString();
    }

    @Override
    public List<String> translateBatch(List<String> texts, String languageCode)
            throws TranslationException {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (texts.size() == 1) {
            return List.of(translate(texts.get(0), languageCode));
        }

        String joined = String.join(LINE_SEPARATOR, texts);
        String responseBody = request(joined, languageCode);
        JsonNode root = parse(responseBody);
        JsonNode results = root.path("trans_result");
        if (!results.isArray() || results.isEmpty()) {
            throw new TranslationException("批量翻译接口未返回译文：" + responseBody);
        }

        List<String> translated = new ArrayList<>(results.size());
        for (JsonNode item : results) {
            translated.add(item.path("dst").asText(""));
        }

        if (translated.size() != texts.size()) {
            throw new TranslationException(
                    "批量译文行数不一致：输入 " + texts.size() + " 行，返回 "
                            + translated.size() + " 行");
        }
        return translated;
    }

    /**
     * 组装并发送一次请求，返回响应体。
     */
    private String request(String query, String languageCode) throws TranslationException {
        if (properties.getAppId().isBlank() || properties.getSecretKey().isBlank()) {
            throw new TranslationException(
                    "未配置百度翻译 appId / secretKey，无法调用翻译接口");
        }

        String salt = Long.toString(System.currentTimeMillis());
        String sign = sign(properties.getAppId(), query, salt, properties.getSecretKey());

        String form = "q=" + encode(query)
                + "&from=" + encode(mapLanguage(languageCode))
                + "&to=" + encode(properties.getTargetLang())
                + "&appid=" + encode(properties.getAppId())
                + "&salt=" + encode(salt)
                + "&sign=" + encode(sign);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(properties.getEndpoint()))
                .timeout(Duration.ofMillis(properties.getTimeoutMs()))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new TranslationException(
                        "翻译接口 HTTP 状态异常：" + response.statusCode());
            }
            return response.body();
        } catch (IOException e) {
            throw new TranslationException("翻译接口网络异常：" + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TranslationException("翻译请求被中断", e);
        }
    }

    /**
     * 解析响应并检查错误码。
     */
    private JsonNode parse(String responseBody) throws TranslationException {
        JsonNode root;
        try {
            root = objectMapper.readTree(responseBody);
        } catch (IOException e) {
            throw new TranslationException("翻译接口返回内容无法解析：" + e.getMessage(), e);
        }

        String errorCode = root.path("error_code").asText("0");
        if (!"0".equals(errorCode)) {
            String errorMessage = root.path("error_msg").asText("未知错误");
            log.warn("百度翻译返回错误 {}：{}", errorCode, errorMessage);
            throw new TranslationException(
                    "翻译接口返回错误 " + errorCode + "：" + errorMessage);
        }
        return root;
    }

    /**
     * 系统内部语种代码转百度接口代码：ja → jp，ko → kor。
     */
    String mapLanguage(String languageCode) {
        if (languageCode == null) {
            return "auto";
        }
        return switch (languageCode.toLowerCase()) {
            case "ja", "jp" -> "jp";
            case "ko", "kor" -> "kor";
            case "en" -> "en";
            case "zh" -> "zh";
            default -> languageCode;
        };
    }

    /**
     * 百度签名：MD5(appId + q + salt + secretKey)。
     */
    static String sign(String appId, String query, String salt, String secretKey)
            throws TranslationException {
        String raw = appId + query + salt + secretKey;
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new TranslationException("当前 JDK 不支持 MD5", e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
