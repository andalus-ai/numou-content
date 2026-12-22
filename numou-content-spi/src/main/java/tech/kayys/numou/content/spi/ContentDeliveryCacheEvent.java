package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable invalidation intent. NULL site/locale identifies a legacy tenant/slug
 * projection; otherwise consumers invalidate the site/locale/slug route key.
 */
public record ContentDeliveryCacheEvent(UUID eventId, String contentId, String oldSlug, String newSlug,
        Integer oldRevisionNumber, Integer newRevisionNumber, String reason, Instant createdAt,
        UUID siteId, String localeTag) {
    public ContentDeliveryCacheEvent {
        Objects.requireNonNull(eventId); Objects.requireNonNull(contentId);
        Objects.requireNonNull(reason); Objects.requireNonNull(createdAt);
        if ((siteId == null) != (localeTag == null))
            throw new IllegalArgumentException("siteId and localeTag must both be present or absent");
    }

    /** Backward-compatible constructor for legacy M9 invalidation events. */
    public ContentDeliveryCacheEvent(UUID eventId, String contentId, String oldSlug, String newSlug,
            Integer oldRevisionNumber, Integer newRevisionNumber, String reason, Instant createdAt) {
        this(eventId, contentId, oldSlug, newSlug, oldRevisionNumber, newRevisionNumber,
                reason, createdAt, null, null);
    }

    public boolean siteScoped() { return siteId != null; }
}
