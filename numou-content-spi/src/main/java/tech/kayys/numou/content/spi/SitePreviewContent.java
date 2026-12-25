package tech.kayys.numou.content.spi;

import java.util.Objects;
import java.util.UUID;

/** Exact immutable revision returned by a site-scoped preview read. */
public record SitePreviewContent(UUID siteId, String contentId, int revisionNumber,
        String requestedLocale, String resolvedLocale, String title, String body) {
    public SitePreviewContent {
        Objects.requireNonNull(siteId);
        Objects.requireNonNull(contentId);
        Objects.requireNonNull(requestedLocale);
        Objects.requireNonNull(title);
        Objects.requireNonNull(body);
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
    }
}
