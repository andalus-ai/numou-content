package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Published content snapshot delivered through a site/locale route. */
public record SitePublicContent(UUID siteId, String contentId, int revisionNumber,
        String requestedLocale, String resolvedLocale, String slug,
        String title, String body, Instant publishedAt) {
    public SitePublicContent {
        Objects.requireNonNull(siteId); Objects.requireNonNull(contentId);
        Objects.requireNonNull(requestedLocale); Objects.requireNonNull(resolvedLocale);
        Objects.requireNonNull(slug); Objects.requireNonNull(title);
        Objects.requireNonNull(body); Objects.requireNonNull(publishedAt);
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
    }
}
