package tech.kayys.numou.content.application;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentPublicationTarget;
import tech.kayys.numou.content.spi.ContentPublicationTargetRepository;
import tech.kayys.numou.content.spi.PublicationActorContext;
/** Explicit publication operations; editorial approval remains owned by the content lifecycle. */
public final class PublicationTargetAdministrationService {
 private static final Pattern SLUG=Pattern.compile("[^\\s/\\\\?#]{1,500}");
 private final ContentPublicationTargetRepository repository;
 private final LocaleFallbackPolicy locales;
 public PublicationTargetAdministrationService(ContentPublicationTargetRepository repository,LocaleFallbackPolicy locales){
  this.repository=Objects.requireNonNull(repository);this.locales=Objects.requireNonNull(locales);
 }
 public void publish(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedRevision,String slug){
  publish(tenantId,contentId,siteId,localeTag,expectedRevision,slug,null);
 }
 public void publish(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedRevision,String slug,PublicationActorContext actorContext){
  requireIdentity(tenantId,contentId,siteId);if(expectedRevision<1)throw new IllegalArgumentException("expectedRevision must be positive");
  if(!repository.publish(tenantId,contentId,siteId,locales.normalize(localeTag),expectedRevision,normalizeSlug(slug),actorContext))
   throw new IllegalStateException("Content is not approved at the expected revision, or the route already exists / site locale is unavailable");
 }
 public void replace(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedPublishedRevision,int newRevision,String slug){
  replace(tenantId,contentId,siteId,localeTag,expectedPublishedRevision,newRevision,slug,null);
 }
 public void replace(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedPublishedRevision,int newRevision,String slug,PublicationActorContext actorContext){
  requireIdentity(tenantId,contentId,siteId);
  if(expectedPublishedRevision<1||newRevision<1)throw new IllegalArgumentException("revision numbers must be positive");
  if(!repository.replace(tenantId,contentId,siteId,locales.normalize(localeTag),expectedPublishedRevision,newRevision,normalizeSlug(slug),actorContext))
   throw new IllegalStateException("Publication target changed, content is not approved at the expected revision, or site locale is unavailable");
 }
 public void unpublish(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedPublishedRevision){
  unpublish(tenantId,contentId,siteId,localeTag,expectedPublishedRevision,null);
 }
 public void unpublish(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag,int expectedPublishedRevision,PublicationActorContext actorContext){
  requireIdentity(tenantId,contentId,siteId);if(expectedPublishedRevision<1)throw new IllegalArgumentException("expectedPublishedRevision must be positive");
  if(!repository.unpublish(tenantId,contentId,siteId,locales.normalize(localeTag),expectedPublishedRevision,actorContext))
   throw new IllegalStateException("Publication target is absent or no longer at the expected revision");
 }
 public Optional<ContentPublicationTarget> find(TenantId tenantId,ContentId contentId,UUID siteId,String localeTag){
  requireIdentity(tenantId,contentId,siteId);return repository.find(tenantId,contentId,siteId,locales.normalize(localeTag));
 }
 public List<ContentPublicationTarget> listBySite(TenantId tenantId,UUID siteId,int limit){
  Objects.requireNonNull(tenantId);Objects.requireNonNull(siteId);if(limit<1||limit>100)throw new IllegalArgumentException("limit must be between 1 and 100");
  return List.copyOf(repository.listBySite(tenantId,siteId,limit));
 }
 private void requireIdentity(TenantId t,ContentId c,UUID s){Objects.requireNonNull(t);Objects.requireNonNull(c);Objects.requireNonNull(s);}
 private String normalizeSlug(String slug){
  Objects.requireNonNull(slug,"publicSlug");String value=slug.trim();
  if(!SLUG.matcher(value).matches())throw new IllegalArgumentException("publicSlug must be 1..500 characters without whitespace or path/query separators");
  return value;
 }
}
