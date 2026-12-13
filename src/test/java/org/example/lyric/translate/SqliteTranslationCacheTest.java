package org.example.lyric.translate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteTranslationCacheTest {

    @TempDir
    Path tempDir;

    @Test
    void testPutAndGet() {
        Path database = tempDir.resolve("cache.db");
        try (SqliteTranslationCache cache = new SqliteTranslationCache(database.toString())) {
            cache.put("en", "hello", "你好");

            assertEquals(Optional.of("你好"), cache.get("en", "hello"));
            assertTrue(cache.get("en", "missing").isEmpty());
            assertEquals(1, cache.size());
        }
    }

    @Test
    void testCacheSurvivesReopen() {
        Path database = tempDir.resolve("persistent.db");
        try (SqliteTranslationCache cache = new SqliteTranslationCache(database.toString())) {
            cache.put("ja", "こんにちは", "你好");
        }

        try (SqliteTranslationCache reopened =
                     new SqliteTranslationCache(database.toString())) {
            assertEquals(Optional.of("你好"), reopened.get("ja", "こんにちは"));
            assertEquals(1, reopened.size());
        }
    }

    @Test
    void testLanguageIsPartOfTheKey() {
        Path database = tempDir.resolve("key.db");
        try (SqliteTranslationCache cache = new SqliteTranslationCache(database.toString())) {
            cache.put("en", "same", "英语");
            cache.put("ja", "same", "日语");

            assertEquals(Optional.of("英语"), cache.get("en", "same"));
            assertEquals(Optional.of("日语"), cache.get("ja", "same"));
        }
    }

    @Test
    void testBatchPutAndReplace() {
        Path database = tempDir.resolve("batch.db");
        try (SqliteTranslationCache cache = new SqliteTranslationCache(database.toString())) {
            cache.putAll("en", Map.of("one", "一", "two", "二"));
            assertEquals(2, cache.size());

            cache.put("en", "one", "壹");
            assertEquals(Optional.of("壹"), cache.get("en", "one"));
            assertEquals(2, cache.size());
        }
    }

    @Test
    void testInMemoryDatabase() {
        try (SqliteTranslationCache cache = new SqliteTranslationCache(":memory:")) {
            cache.put("en", "hello", "你好");
            assertEquals(Optional.of("你好"), cache.get("en", "hello"));
            assertFalse(cache.size() < 1);
        }
    }
}
