package shortener.core;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShortLinkTest {

    private ShortLink link(int maxClicks, Instant expiresAt) {
        return new ShortLink("abc123", "https://example.com",
                UUID.randomUUID(), Instant.now(), expiresAt, maxClicks);
    }

    @Test
    void newLinkIsActive() {
        assertTrue(link(5, Instant.now().plusSeconds(3600)).isActive());
    }

    @Test
    void expiredLinkIsNotActive() {
        ShortLink l = link(5, Instant.now().minusSeconds(1));
        assertTrue(l.isExpired());
        assertFalse(l.isActive());
    }

    @Test
    void limitReachedMakesLinkInactive() {
        ShortLink l = link(2, Instant.now().plusSeconds(3600));
        l.incrementClicks();
        assertTrue(l.isActive());
        l.incrementClicks();
        assertTrue(l.isLimitReached());
        assertFalse(l.isActive());
    }

    @Test
    void setMaxClicksAffectsActiveState() {
        ShortLink l = link(5, Instant.now().plusSeconds(3600));
        l.incrementClicks();
        l.incrementClicks();
        assertTrue(l.isActive());
        l.setMaxClicks(2);
        assertFalse(l.isActive());
    }
}