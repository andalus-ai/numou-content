package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;

/** Immutable audit fact emitted by a publication-target transition. */
public record PublicationHistoryEntry(TenantId tenantId, UUID eventId, ContentId contentId,
        UUID siteId, String localeTag, Action action, int publishedRevisionNumber,
        String publicSlug, String actorId, String correlationId, Instant occurredAt) {
    public enum Action { PUBLISHED, UNPUBLISHED }

    public PublicationHistoryEntry {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(eventId); Objects.requireNonNull(contentId);
        Objects.requireNonNull(siteId); Objects.requireNonNull(localeTag); Objects.requireNonNull(action);
        Objects.requireNonNull(publicSlug); Objects.requireNonNull(occurredAt);
        if (publishedRevisionNumber < 1) throw new IllegalArgumentException("publishedRevisionNumber must be positive");
    }
}
