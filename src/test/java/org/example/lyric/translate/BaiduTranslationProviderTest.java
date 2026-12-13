package org.example.lyric.translate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaiduTranslationProviderTest {

    @Test
    void testSignatureMatchesOfficialExample() throws Exception {
        // 百度翻译文档示例：appid=2015063000000001, q=apple, salt=1435660288, key=12345678
        String sign = BaiduTranslationProvider.sign(
                "2015063000000001", "apple", "1435660288", "12345678");
        assertEquals("f89f9594663708c1605f3d736d01d2d4", sign);
    }

    @Test
    void testLanguageMapping() {
        TranslationProperties properties = new TranslationProperties();
        BaiduTranslationProvider provider = new BaiduTranslationProvider(
                properties, new ObjectMapper());

        assertEquals("jp", provider.mapLanguage("ja"));
        assertEquals("kor", provider.mapLanguage("ko"));
        assertEquals("en", provider.mapLanguage("en"));
        assertEquals("zh", provider.mapLanguage("zh"));
    }

    @Test
    void testBatchTranslationSendsOneRequestAndParsesLines() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>();
        HttpServer server = startServer("""
                {"from":"en","to":"zh","trans_result":[
                  {"src":"Hello","dst":"你好"},
                  {"src":"world","dst":"世界"}
                ]}
                """, capturedBody, 200);

        try {
            TranslationProperties properties = propertiesFor(server);
            BaiduTranslationProvider provider = new BaiduTranslationProvider(
                    properties, new ObjectMapper());

            List<String> translated = provider.translateBatch(
                    List.of("Hello", "world"), "en");

            assertEquals(List.of("你好", "世界"), translated);
            String body = capturedBody.get();
            assertTrue(body.contains("q=Hello%0Aworld"), "多行应用换行拼接：" + body);
            assertTrue(body.contains("from=en"));
            assertTrue(body.contains("to=zh"));
            assertTrue(body.contains("appid=test-app"));
            assertTrue(body.contains("sign="));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void testErrorCodeBecomesException() throws Exception {
        HttpServer server = startServer(
                "{\"error_code\":\"54003\",\"error_msg\":\"Invalid Access Limit\"}",
                new AtomicReference<>(), 200);

        try {
            BaiduTranslationProvider provider = new BaiduTranslationProvider(
                    propertiesFor(server), new ObjectMapper());

            TranslationException exception = assertThrows(TranslationException.class,
                    () -> provider.translate("Hello", "en"));
            assertTrue(exception.getMessage().contains("54003"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void testMissingCredentialsFailFast() {
        TranslationProperties properties = new TranslationProperties();
        BaiduTranslationProvider provider = new BaiduTranslationProvider(
                properties, new ObjectMapper());

        TranslationException exception = assertThrows(TranslationException.class,
                () -> provider.translate("Hello", "en"));
        assertTrue(exception.getMessage().contains("appId"));
    }

    private TranslationProperties propertiesFor(HttpServer server) {
        TranslationProperties properties = new TranslationProperties();
        properties.setEnabled(true);
        properties.setAppId("test-app");
        properties.setSecretKey("test-key");
        properties.setEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/api");
        properties.setTimeoutMs(3000);
        return properties;
    }

    private HttpServer startServer(String responseJson,
                                   AtomicReference<String> capturedBody,
                                   int status) throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api", exchange -> {
            String body = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            capturedBody.set(body);

            byte[] bytes = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }
}
