package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Preview grant pinned to one immutable revision and optionally one site/locale context. */
public record PreviewGrant(UUID tokenId, String contentId, int revisionNumber,
        Instant expiresAt, UUID siteId, String localeTag) {
    public PreviewGrant {
        Objects.requireNonNull(tokenId); Objects.requireNonNull(contentId); Objects.requireNonNull(expiresAt);
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
        if ((siteId == null) != (localeTag == null))
            throw new IllegalArgumentException("siteId and localeTag must both be present or absent");
    }
    /** Backward-compatible constructor for generic tenant/revision preview grants. */
    public PreviewGrant(UUID tokenId, String contentId, int revisionNumber, Instant expiresAt) {
        this(tokenId, contentId, revisionNumber, expiresAt, null, null);
    }
}
