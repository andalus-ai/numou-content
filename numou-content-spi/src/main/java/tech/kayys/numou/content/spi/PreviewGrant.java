package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PreviewGrant(UUID tokenId, String contentId, int revisionNumber, Instant expiresAt) {
    public PreviewGrant {
        Objects.requireNonNull(tokenId); Objects.requireNonNull(contentId); Objects.requireNonNull(expiresAt);
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
    }
}
