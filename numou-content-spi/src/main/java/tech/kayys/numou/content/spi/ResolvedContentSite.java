package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.util.Objects;
import java.util.UUID;

/** Site identity derived from a verified hostname, never from caller-supplied tenant/site IDs. */
public record ResolvedContentSite(TenantId tenantId, UUID siteId, String siteKey, String defaultLocale) {
    public ResolvedContentSite {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        Objects.requireNonNull(siteKey); Objects.requireNonNull(defaultLocale);
    }
}
