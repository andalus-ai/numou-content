package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Site-scoped public read port. Locale candidates are ordered by application policy. */
public interface SitePublicContentRepository {
    Optional<SitePublicContent> findPublishedBySiteLocaleSlug(
            TenantId tenantId, UUID siteId, String requestedLocale,
            List<String> localeCandidates, String slug);
}
