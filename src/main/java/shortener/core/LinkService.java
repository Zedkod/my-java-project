package shortener.core;

import shortener.config.AppConfig;
import shortener.core.ShortLink;
import shortener.infra.LinkRepository;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Бизнес-логика: создание, переход, редактирование, удаление,
 * фоновое удаление просроченных ссылок.
 */
public class LinkService {

    private final LinkRepository repository;
    private final CodeGenerator generator;
    private final AppConfig config;
    private ScheduledExecutorService scheduler;

    public LinkService(LinkRepository repository, CodeGenerator generator, AppConfig config) {
        this.repository = repository;
        this.generator = generator;
        this.config = config;
    }

    // Создание

    public ShortLink createLink(UUID ownerId, String url, Integer maxClicks) {
        validateUrl(url);
        int limit = (maxClicks == null) ? config.getDefaultMaxClicks() : maxClicks;
        if (limit <= 0) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }

        String code = generateUniqueCode();
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(config.getTtlSeconds());
        ShortLink link = new ShortLink(code, url, ownerId, now, expiresAt, limit);
        repository.save(link);
        return link;
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String code = generator.generate();
            if (!repository.existsByCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Не удалось сгенерировать уникальный код, попробуйте ещё раз");
    }

    private void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL не может быть пустым");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new IllegalArgumentException("URL должен начинаться с http:// или https://");
            }
            if (uri.getHost() == null) {
                throw new IllegalArgumentException("URL должен содержать хост");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Некорректный URL: " + url);
        }
    }

    // Переход

    public ShortLink resolve(String code) {
        ShortLink link = repository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Ссылка не найдена: " + code));

        if (link.isExpired()) {
            throw new IllegalStateException("Время жизни ссылки истекло");
        }
        if (link.isLimitReached()) {
            throw new IllegalStateException("Лимит переходов исчерпан");
        }
        link.incrementClicks();
        return link;
    }

    // Управление (только владелец)

    public ShortLink editMaxClicks(UUID userId, String code, int newMaxClicks) {
        ShortLink link = getOwnedLink(userId, code);
        if (newMaxClicks <= 0) {
            throw new IllegalArgumentException("Лимит переходов должен быть положительным");
        }
        link.setMaxClicks(newMaxClicks);
        return link;
    }

    public void deleteLink(UUID userId, String code) {
        getOwnedLink(userId, code);
        repository.delete(code);
    }

    public List<ShortLink> getUserLinks(UUID userId) {
        return repository.findByOwner(userId);
    }

    private ShortLink getOwnedLink(UUID userId, String code) {
        ShortLink link = repository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("Ссылка не найдена: " + code));
        if (!link.getOwnerId().equals(userId)) {
            throw new IllegalStateException("Нет прав на управление этой ссылкой");
        }
        return link;
    }

    // Автоудаление по TTL

    public void startCleanup() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "cleanup");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(
                this::cleanup,
                config.getCleanupIntervalSeconds(),
                config.getCleanupIntervalSeconds(),
                TimeUnit.SECONDS
        );
    }

    public void stopCleanup() {
        if (scheduler != null) scheduler.shutdownNow();
    }

    /** Пакетная видимость для тестов — ручной запуск удаления просроченных. */
    void cleanup() {
        Instant now = Instant.now();
        for (ShortLink link : repository.findAll()) {
            if (!now.isBefore(link.getExpiresAt())) {
                repository.delete(link.getCode());
                System.out.println("[Уведомление] Ссылка " + link.getCode()
                        + " (владелец " + link.getOwnerId() + ") удалена по истечении TTL");
            }
        }
    }
}