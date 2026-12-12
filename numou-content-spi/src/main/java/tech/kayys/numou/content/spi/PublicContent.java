package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;

/** Public-safe snapshot of one immutable revision that has actually been published. */
public record PublicContent(String contentId, int revisionNumber, String slug,
        String title, String body, Instant publishedAt) {
    public PublicContent {
        Objects.requireNonNull(contentId); Objects.requireNonNull(slug);
        Objects.requireNonNull(title); Objects.requireNonNull(body); Objects.requireNonNull(publishedAt);
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
    }
}
