package tech.kayys.numou.content.application;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicationHistoryEntry;
import tech.kayys.numou.content.spi.PublicationHistoryRepository;

/** Read-only publication audit use case; all queries are tenant and route scoped. */
public final class PublicationHistoryService {
    private final PublicationHistoryRepository repository;
    private final LocaleFallbackPolicy locales;

    public PublicationHistoryService(PublicationHistoryRepository repository, LocaleFallbackPolicy locales) {
        this.repository = Objects.requireNonNull(repository);
        this.locales = Objects.requireNonNull(locales);
    }

    public List<PublicationHistoryEntry> listByTarget(TenantId tenantId, ContentId contentId,
            UUID siteId, String localeTag, Instant beforeOccurredAt, UUID beforeEventId, int limit) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(contentId); Objects.requireNonNull(siteId);
        if ((beforeOccurredAt == null) != (beforeEventId == null))
            throw new IllegalArgumentException("Both cursor timestamp and event ID must be supplied together");
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        return List.copyOf(repository.listByTarget(tenantId, contentId, siteId,
                locales.normalize(localeTag), beforeOccurredAt, beforeEventId, limit));
    }
}
