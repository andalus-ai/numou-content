package tech.kayys.numou.content.application;

import tech.kayys.numou.content.spi.PreviewGrant;
import tech.kayys.numou.content.spi.SitePreviewContent;
import tech.kayys.numou.content.spi.SitePreviewContentRepository;
import tech.kayys.numou.content.spi.ResolvedContentSite;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Resolves site preview reads from a verified host and a token explicitly bound
 * to that exact tenant, site, locale and immutable revision.
 */
public final class SitePreviewContentResolutionService {
    private final SiteDomainResolutionService sites;
    private final PreviewTokenService tokens;
    private final SitePreviewContentRepository content;
    private final LocaleFallbackPolicy locales;

    public SitePreviewContentResolutionService(SiteDomainResolutionService sites,
            PreviewTokenService tokens, SitePreviewContentRepository content,
            LocaleFallbackPolicy locales) {
        this.sites = Objects.requireNonNull(sites);
        this.tokens = Objects.requireNonNull(tokens);
        this.content = Objects.requireNonNull(content);
        this.locales = Objects.requireNonNull(locales);
    }

    /** Invalid credentials, unknown hosts and scope mismatches all return empty. */
    public Optional<SitePreviewContent> resolve(String host, String requestedLocale, String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        final String locale;
        try {
            locale = locales.normalize(requestedLocale);
        } catch (RuntimeException invalidLocale) {
            return Optional.empty();
        }
        final Optional<ResolvedContentSite> resolved;
        try {
            resolved = sites.resolve(host);
        } catch (RuntimeException invalidHost) {
            return Optional.empty();
        }
        if (resolved.isEmpty()) return Optional.empty();

        ResolvedContentSite site = resolved.get();
        Optional<PreviewGrant> grant = tokens.resolve(site.tenantId(), token);
        if (grant.isEmpty()) return Optional.empty();
        PreviewGrant credential = grant.get();

        // A generic grant has no site/locale authority and cannot be upgraded
        // into a site-scoped preview by supplying a Host or locale at read time.
        if (credential.siteId() == null || credential.localeTag() == null) return Optional.empty();
        if (!site.siteId().equals(credential.siteId())
                || !locale.equals(credential.localeTag())) return Optional.empty();

        List<String> candidates = locales.candidates(locale, site.defaultLocale());
        return content.findRevision(site.tenantId(), site.siteId(), locale, candidates,
                credential.contentId(), credential.revisionNumber());
    }
}
