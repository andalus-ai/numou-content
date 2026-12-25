package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-scoped persistence port for site configuration and lifecycle. */
public interface ContentSiteRepository {
    /** Inserts a new site. Returns false when the tenant/site ID or site key is already in use. */
    boolean create(ContentSite site);
    Optional<ContentSite> find(TenantId tenantId, UUID siteId);
    List<ContentSite> list(TenantId tenantId, int limit);
    /** Updates display name and default locale; identity and site key are immutable. */
    boolean updateConfiguration(TenantId tenantId, UUID siteId, String displayName, String defaultLocale);
    /** Deactivation is terminal; associated domains and publication history remain retained. */
    boolean deactivate(TenantId tenantId, UUID siteId);
}
