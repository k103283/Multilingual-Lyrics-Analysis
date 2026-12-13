
package org.example.lyric.translate;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Optional;

/**
 * 基于 SQLite 的译文持久化缓存（组员 C）。
 *
 * <p>以“语种 + 原文”为主键保存译文，进程重启后仍然有效；同一首歌第二次分析时
 * 直接命中缓存，不再消耗翻译接口额度。数据库不可用（例如目录无写权限）只记录
 * 警告并退化为不缓存，不影响歌词分析主流程。</p>
 */
@Component
public class SqliteTranslationCache implements TranslationCache, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SqliteTranslationCache.class);

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS translation_cache (
                language_code TEXT NOT NULL,
                source        TEXT NOT NULL,
                translated    TEXT NOT NULL,
                updated_at    INTEGER NOT NULL,
                PRIMARY KEY (language_code, source)
            )
            """;

    private final String databasePath;

    private Connection connection;

    private boolean unavailable;

    @Autowired
    public SqliteTranslationCache(TranslationProperties properties) {
        this(properties.getCachePath());
    }

    public SqliteTranslationCache(String databasePath) {
        this.databasePath = databasePath == null || databasePath.isBlank()
                ? "data/translation-cache.db"
                : databasePath;
    }

    @Override
    public synchronized Optional<String> get(String languageCode, String source) {
        Connection connection = connection();
        if (connection == null) {
            return Optional.empty();
        }

        String sql = "SELECT translated FROM translation_cache "
                + "WHERE language_code = ? AND source = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, languageCode);
            statement.setString(2, source);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.ofNullable(resultSet.getString(1));
                }
            }
        } catch (SQLException e) {
            log.warn("读取译文缓存失败：{}", e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public synchronized void put(String languageCode, String source, String translated) {
        putAll(languageCode, Map.of(source, translated));
    }

    @Override
    public synchronized void putAll(String languageCode, Map<String, String> entries) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        Connection connection = connection();
        if (connection == null) {
            return;
        }

        String sql = "INSERT OR REPLACE INTO translation_cache "
                + "(language_code, source, translated, updated_at) VALUES (?, ?, ?, ?)";
        boolean originalAutoCommit = true;
        try {
            originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                long now = System.currentTimeMillis();
                for (Map.Entry<String, String> entry : entries.entrySet()) {
                    statement.setString(1, languageCode);
                    statement.setString(2, entry.getKey());
                    statement.setString(3, entry.getValue());
                    statement.setLong(4, now);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            connection.commit();
        } catch (SQLException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
                // 回滚失败时忽略，缓存本身不应影响主流程
            }
            log.warn("写入译文缓存失败：{}", e.getMessage());
        } finally {
            try {
                connection.setAutoCommit(originalAutoCommit);
            } catch (SQLException ignored) {
                // 连接已失效时忽略，下次访问会重新建立
            }
        }
    }

    @Override
    public synchronized int size() {
        Connection connection = connection();
        if (connection == null) {
            return 0;
        }
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "SELECT COUNT(*) FROM translation_cache")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            log.warn("统计译文缓存失败：{}", e.getMessage());
            return 0;
        }
    }

    /**
     * 惰性建立连接并建表。
     */
    private Connection connection() {
        if (unavailable) {
            return null;
        }
        try {
            if (connection == null || connection.isClosed()) {
                prepareDirectory();
                connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate(CREATE_TABLE_SQL);
                }
            }
            return connection;
        } catch (Exception e) {
            unavailable = true;
            log.warn("译文缓存不可用（{}）：{}", databasePath, e.getMessage());
            return null;
        }
    }

    private void prepareDirectory() throws java.io.IOException {
        if (":memory:".equals(databasePath)) {
            return;
        }
        Path parent = Path.of(databasePath).toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    @Override
    @PreDestroy
    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                log.warn("关闭译文缓存连接失败：{}", e.getMessage());
            } finally {
                connection = null;
            }
        }
    }
}
