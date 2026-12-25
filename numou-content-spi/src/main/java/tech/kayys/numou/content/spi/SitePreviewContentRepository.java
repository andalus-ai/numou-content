package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads an exact immutable revision in an active tenant-owned site context. */
public interface SitePreviewContentRepository {
    Optional<SitePreviewContent> findRevision(TenantId tenantId, UUID siteId,
            String requestedLocale, List<String> localeCandidates,
            String contentId, int revisionNumber);
}
