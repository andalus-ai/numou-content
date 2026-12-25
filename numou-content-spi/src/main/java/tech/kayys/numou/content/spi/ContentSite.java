package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Tenant-owned site configuration returned by site administration operations. */
public record ContentSite(TenantId tenantId, UUID siteId, String siteKey, String displayName,
        String defaultLocale, boolean active, Instant createdAt, Instant updatedAt) {
    public ContentSite {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        Objects.requireNonNull(siteKey); Objects.requireNonNull(displayName);
        Objects.requireNonNull(defaultLocale); Objects.requireNonNull(createdAt); Objects.requireNonNull(updatedAt);
    }
}
