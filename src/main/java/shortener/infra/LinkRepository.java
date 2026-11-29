package shortener.infra;

import shortener.core.ShortLink;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * in-memory хранилище.
 * Хранит ссылки в двух индексах: по коду и по владельцу.
 */
public class LinkRepository {

    private final Map<String, ShortLink> byCode = new ConcurrentHashMap<>();
    private final Map<UUID, Set<ShortLink>> byOwner = new ConcurrentHashMap<>();

    public void save(ShortLink link) {
        byCode.put(link.getCode(), link);
        byOwner.computeIfAbsent(link.getOwnerId(), k -> ConcurrentHashMap.newKeySet())
                .add(link);
    }

    public Optional<ShortLink> findByCode(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public List<ShortLink> findByOwner(UUID ownerId) {
        Set<ShortLink> set = byOwner.get(ownerId);
        return set == null ? List.of() : new ArrayList<>(set);
    }

    public void delete(String code) {
        ShortLink link = byCode.remove(code);
        if (link != null) {
            Set<ShortLink> set = byOwner.get(link.getOwnerId());
            if (set != null) set.remove(link);
        }
    }

    public boolean existsByCode(String code) {
        return byCode.containsKey(code);
    }

    public Collection<ShortLink> findAll() {
        return new ArrayList<>(byCode.values());
    }
}