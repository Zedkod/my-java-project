package shortener.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Конфигурация приложения. Значения читаются из файла config.properties.
 */
public class AppConfig {

    private final long ttlSeconds;
    private final int defaultMaxClicks;
    private final int codeLength;
    private final long cleanupIntervalSeconds;

    public AppConfig(long ttlSeconds, int defaultMaxClicks, int codeLength, long cleanupIntervalSeconds) {
        this.ttlSeconds = ttlSeconds;
        this.defaultMaxClicks = defaultMaxClicks;
        this.codeLength = codeLength;
        this.cleanupIntervalSeconds = cleanupIntervalSeconds;
    }

    public static AppConfig load(String path) throws IOException {
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(Path.of(path))) {
            props.load(in);
        }
        return new AppConfig(
                Long.parseLong(props.getProperty("link.ttl.seconds", "86400")),
                Integer.parseInt(props.getProperty("link.default.max.clicks", "10")),
                Integer.parseInt(props.getProperty("link.code.length", "8")),
                Long.parseLong(props.getProperty("cleanup.interval.seconds", "30"))
        );
    }

    public long getTtlSeconds()             { return ttlSeconds; }
    public int getDefaultMaxClicks()        { return defaultMaxClicks; }
    public int getCodeLength()              { return codeLength; }
    public long getCleanupIntervalSeconds() { return cleanupIntervalSeconds; }
}