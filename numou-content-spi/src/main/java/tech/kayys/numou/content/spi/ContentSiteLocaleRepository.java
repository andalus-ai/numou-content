package tech.kayys.numou.content.spi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.content.domain.TenantId;
/** Tenant/site-scoped persistence port for supported site locales. */
public interface ContentSiteLocaleRepository {
 boolean enable(TenantId tenantId, UUID siteId, String localeTag);
 List<ContentSiteLocale> list(TenantId tenantId, UUID siteId);
 Optional<ContentSiteLocale> find(TenantId tenantId, UUID siteId, String localeTag);
 boolean setDefault(TenantId tenantId, UUID siteId, String localeTag);
 boolean retire(TenantId tenantId, UUID siteId, String localeTag);
}