package tech.kayys.numou.content.spi;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.content.domain.TenantId;
/** Immutable publication route pinned to an exact content revision. */
public record ContentPublicationTarget(TenantId tenantId, String contentId, UUID siteId,
 String localeTag, int publishedRevisionNumber, String publicSlug, Instant publishedAt, Instant updatedAt) {
 public ContentPublicationTarget {
  Objects.requireNonNull(tenantId); Objects.requireNonNull(contentId); Objects.requireNonNull(siteId);
  Objects.requireNonNull(localeTag); Objects.requireNonNull(publicSlug); Objects.requireNonNull(publishedAt); Objects.requireNonNull(updatedAt);
  if(publishedRevisionNumber<1) throw new IllegalArgumentException("publishedRevisionNumber must be positive");
 }
}