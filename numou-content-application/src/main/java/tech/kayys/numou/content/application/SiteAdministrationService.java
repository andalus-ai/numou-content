package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSite;
import tech.kayys.numou.content.spi.ContentSiteRepository;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Tenant-scoped site creation, configuration and terminal deactivation use cases. */
public final class SiteAdministrationService {
    private static final Pattern SITE_KEY = Pattern.compile("[a-z0-9][a-z0-9-]{0,62}");
    private static final int MAX_LIST_LIMIT = 100;
    private final ContentSiteRepository repository;
    private final LocaleFallbackPolicy locales;
    private final Clock clock;

    public SiteAdministrationService(ContentSiteRepository repository, LocaleFallbackPolicy locales, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.locales = Objects.requireNonNull(locales);
        this.clock = Objects.requireNonNull(clock);
    }

    public ContentSite create(TenantId tenantId, UUID siteId, String siteKey, String displayName,
            String defaultLocale) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        String key = normalizeKey(siteKey);
        String name = validateDisplayName(displayName);
        String locale = locales.normalize(defaultLocale);
        var now = clock.instant();
        var site = new ContentSite(tenantId, siteId, key, name, locale, true, now, now);
        if (!repository.create(site))
            throw new IllegalStateException("Site ID or site key is already in use for this tenant");
        return site;
    }

    public Optional<ContentSite> find(TenantId tenantId, UUID siteId) {
        return repository.find(Objects.requireNonNull(tenantId), Objects.requireNonNull(siteId));
    }

    public List<ContentSite> list(TenantId tenantId, int limit) {
        Objects.requireNonNull(tenantId);
        if (limit < 1 || limit > MAX_LIST_LIMIT)
            throw new IllegalArgumentException("Site list limit must be between 1 and 100");
        return List.copyOf(repository.list(tenantId, limit));
    }

    public boolean updateConfiguration(TenantId tenantId, UUID siteId, String displayName, String defaultLocale) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        return repository.updateConfiguration(tenantId, siteId,
                validateDisplayName(displayName), locales.normalize(defaultLocale));
    }

    public boolean deactivate(TenantId tenantId, UUID siteId) {
        return repository.deactivate(Objects.requireNonNull(tenantId), Objects.requireNonNull(siteId));
    }

    private String normalizeKey(String key) {
        Objects.requireNonNull(key, "siteKey");
        String normalized = key.trim().toLowerCase(java.util.Locale.ROOT);
        if (!SITE_KEY.matcher(normalized).matches()) throw new IllegalArgumentException("Invalid site key");
        return normalized;
    }

    private String validateDisplayName(String name) {
        Objects.requireNonNull(name, "displayName");
        String normalized = name.trim();
        if (normalized.isEmpty() || normalized.length() > 200)
            throw new IllegalArgumentException("Site display name must contain 1 to 200 characters");
        return normalized;
    }
}
