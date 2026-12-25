package tech.kayys.numou.content.application;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteLocale;
import tech.kayys.numou.content.spi.ContentSiteLocaleRepository;
/** Manages enabled locales independently from revision translations and published routes. */
public final class SiteLocaleAdministrationService {
 private final ContentSiteLocaleRepository repository;
 private final LocaleFallbackPolicy localePolicy;
 public SiteLocaleAdministrationService(ContentSiteLocaleRepository repository, LocaleFallbackPolicy localePolicy) {
  this.repository=Objects.requireNonNull(repository); this.localePolicy=Objects.requireNonNull(localePolicy);
 }
 public ContentSiteLocale enable(TenantId tenantId, UUID siteId, String localeTag) {
  Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId); String locale=localePolicy.normalize(localeTag);
  if(!repository.enable(tenantId,siteId,locale)) throw new IllegalStateException("Locale already exists or site is unavailable");
  return repository.find(tenantId,siteId,locale).orElseThrow(()->new IllegalStateException("Enabled locale was not readable"));
 }
 public List<ContentSiteLocale> list(TenantId tenantId, UUID siteId) { return List.copyOf(repository.list(Objects.requireNonNull(tenantId),Objects.requireNonNull(siteId))); }
 public Optional<ContentSiteLocale> find(TenantId tenantId, UUID siteId, String localeTag) {
  return repository.find(Objects.requireNonNull(tenantId),Objects.requireNonNull(siteId),localePolicy.normalize(localeTag));
 }
 public void setDefault(TenantId tenantId, UUID siteId, String localeTag) {
  if(!repository.setDefault(Objects.requireNonNull(tenantId),Objects.requireNonNull(siteId),localePolicy.normalize(localeTag)))
   throw new IllegalStateException("Default locale must be enabled on an active site");
 }
 public void retire(TenantId tenantId, UUID siteId, String localeTag) {
  if(!repository.retire(Objects.requireNonNull(tenantId),Objects.requireNonNull(siteId),localePolicy.normalize(localeTag)))
   throw new IllegalStateException("Cannot retire a default, published, or unavailable locale");
 }
}