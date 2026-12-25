package tech.kayys.numou.content.spi;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.content.domain.TenantId;
/** A locale explicitly enabled for a tenant-owned publishing site. */
public record ContentSiteLocale(TenantId tenantId, UUID siteId, String localeTag, boolean active, Instant createdAt, Instant updatedAt) {
 public ContentSiteLocale { Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId); Objects.requireNonNull(localeTag); Objects.requireNonNull(createdAt); Objects.requireNonNull(updatedAt); }
}