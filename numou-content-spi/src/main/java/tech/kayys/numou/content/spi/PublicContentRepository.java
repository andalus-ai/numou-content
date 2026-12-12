package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.util.Optional;

/** Tenant-scoped read port; implementations must never return drafts or scheduled revisions. */
public interface PublicContentRepository {
    Optional<PublicContent> findPublishedBySlug(TenantId tenantId, String slug);
}
