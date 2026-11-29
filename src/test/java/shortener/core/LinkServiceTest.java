package shortener.core;

import shortener.config.AppConfig;
import shortener.core.ShortLink;
import shortener.infra.LinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LinkServiceTest {

    private LinkService service;
    private LinkRepository repository;
    private UUID userA;
    private UUID userB;

    @BeforeEach
    void setUp() {
        AppConfig config = new AppConfig(3600, 10, 8, 60);
        repository = new LinkRepository();
        service = new LinkService(repository, new CodeGenerator(8), config);
        userA = UUID.randomUUID();
        userB = UUID.randomUUID();
    }

    @Test
    void createsLink() {
        ShortLink link = service.createLink(userA, "https://example.com", 5);
        assertNotNull(link.getCode());
        assertEquals("https://example.com", link.getOriginalUrl());
        assertEquals(userA, link.getOwnerId());
        assertEquals(5, link.getMaxClicks());
    }

    @Test
    void usesDefaultMaxClicksWhenNull() {
        ShortLink link = service.createLink(userA, "https://example.com", null);
        assertEquals(10, link.getMaxClicks());
    }

    @Test
    void differentUsersGetDifferentCodesForSameUrl() {
        ShortLink a = service.createLink(userA, "https://example.com", 5);
        ShortLink b = service.createLink(userB, "https://example.com", 5);
        assertNotEquals(a.getCode(), b.getCode());
    }

    @Test
    void resolveIncrementsCounter() {
        ShortLink link = service.createLink(userA, "https://example.com", 3);
        service.resolve(link.getCode());
        assertEquals(1, link.getCurrentClicks());
    }

    @Test
    void resolveFailsAfterLimitReached() {
        ShortLink link = service.createLink(userA, "https://example.com", 1);
        service.resolve(link.getCode());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.resolve(link.getCode()));
        assertTrue(ex.getMessage().contains("Лимит"));
    }

    @Test
    void resolveFailsAfterExpiration() {
        // TTL = 0 => ссылка сразу просрочена
        AppConfig expiredConfig = new AppConfig(0, 10, 8, 60);
        LinkService expiredService = new LinkService(repository,
                new CodeGenerator(8), expiredConfig);
        ShortLink link = expiredService.createLink(userA, "https://example.com", 5);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> expiredService.resolve(link.getCode()));
        assertTrue(ex.getMessage().contains("истекло"));
    }

    @Test
    void resolveFailsForUnknownCode() {
        assertThrows(IllegalArgumentException.class, () -> service.resolve("nope"));
    }

    @Test
    void editMaxClicksUpdatesValueForOwner() {
        ShortLink link = service.createLink(userA, "https://example.com", 5);
        service.editMaxClicks(userA, link.getCode(), 20);
        assertEquals(20, link.getMaxClicks());
    }

    @Test
    void editMaxClicksForbiddenForNonOwner() {
        ShortLink link = service.createLink(userA, "https://example.com", 5);
        assertThrows(IllegalStateException.class,
                () -> service.editMaxClicks(userB, link.getCode(), 20));
    }

    @Test
    void deleteForbiddenForNonOwner() {
        ShortLink link = service.createLink(userA, "https://example.com", 5);
        assertThrows(IllegalStateException.class,
                () -> service.deleteLink(userB, link.getCode()));
        assertTrue(repository.findByCode(link.getCode()).isPresent());
    }

    @Test
    void deleteRemovesOwnLink() {
        ShortLink link = service.createLink(userA, "https://example.com", 5);
        service.deleteLink(userA, link.getCode());
        assertTrue(repository.findByCode(link.getCode()).isEmpty());
    }

    @Test
    void cleanupRemovesExpiredLinks() {
        AppConfig expiredConfig = new AppConfig(0, 10, 8, 60);
        LinkService svc = new LinkService(repository, new CodeGenerator(8), expiredConfig);
        ShortLink link = svc.createLink(userA, "https://example.com", 5);
        svc.cleanup();
        assertTrue(repository.findByCode(link.getCode()).isEmpty());
    }

    @Test
    void rejectsInvalidUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createLink(userA, "not a url", 5));
        assertThrows(IllegalArgumentException.class,
                () -> service.createLink(userA, "ftp://example.com", 5));
    }

    @Test
    void rejectsBlankUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createLink(userA, "   ", 5));
    }

    @Test
    void rejectsNonPositiveMaxClicks() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createLink(userA, "https://example.com", 0));
    }
}