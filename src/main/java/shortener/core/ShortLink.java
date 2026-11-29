package shortener.core;

import java.time.Instant;
import java.util.UUID;

/**
 * Одна короткая ссылка. Поля, которые меняются во время работы (счётчик и лимит),
 * синхронизированы, чтобы корректно работать с планировщиком.
 */
public class ShortLink {

    private final String code;
    private final String originalUrl;
    private final UUID ownerId;
    private final Instant createdAt;
    private final Instant expiresAt;
    private int maxClicks;
    private int currentClicks;

    public ShortLink(String code, String originalUrl, UUID ownerId,
                     Instant createdAt, Instant expiresAt, int maxClicks) {
        this.code = code;
        this.originalUrl = originalUrl;
        this.ownerId = ownerId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.maxClicks = maxClicks;
        this.currentClicks = 0;
    }

    public synchronized boolean isExpired() {
        return !Instant.now().isBefore(expiresAt);
    }

    public synchronized boolean isLimitReached() {
        return currentClicks >= maxClicks;
    }

    public synchronized boolean isActive() {
        return !isExpired() && !isLimitReached();
    }

    public synchronized void incrementClicks() {
        currentClicks++;
    }

    public synchronized void setMaxClicks(int maxClicks) {
        this.maxClicks = maxClicks;
    }

    public String getCode()                { return code; }
    public String getOriginalUrl()         { return originalUrl; }
    public UUID getOwnerId()               { return ownerId; }
    public Instant getCreatedAt()          { return createdAt; }
    public Instant getExpiresAt()          { return expiresAt; }
    public synchronized int getMaxClicks()     { return maxClicks; }
    public synchronized int getCurrentClicks() { return currentClicks; }
}