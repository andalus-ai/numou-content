package tech.kayys.numou.content.spi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
/** Atomic tenant-scoped administration of immutable site publication routes. */
public interface ContentPublicationTargetRepository {
 boolean publish(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedRevision, String publicSlug);
 boolean replace(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedPublishedRevision, int newRevision, String newPublicSlug);
 boolean unpublish(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedPublishedRevision);
 Optional<ContentPublicationTarget> find(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag);
 List<ContentPublicationTarget> listBySite(TenantId tenantId, UUID siteId, int limit);
}