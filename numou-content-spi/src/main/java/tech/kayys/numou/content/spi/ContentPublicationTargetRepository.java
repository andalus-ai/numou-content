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

 /** Attribution-aware overloads preserve compatibility with existing adapters. */
 default boolean publish(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedRevision, String publicSlug, PublicationActorContext actorContext) {
  return publish(tenantId, contentId, siteId, localeTag, expectedRevision, publicSlug);
 }
 default boolean replace(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedPublishedRevision, int newRevision, String newPublicSlug, PublicationActorContext actorContext) {
  return replace(tenantId, contentId, siteId, localeTag, expectedPublishedRevision, newRevision, newPublicSlug);
 }
 default boolean unpublish(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag,
   int expectedPublishedRevision, PublicationActorContext actorContext) {
  return unpublish(tenantId, contentId, siteId, localeTag, expectedPublishedRevision);
 }

 Optional<ContentPublicationTarget> find(TenantId tenantId, ContentId contentId, UUID siteId, String localeTag);
 List<ContentPublicationTarget> listBySite(TenantId tenantId, UUID siteId, int limit);
}
