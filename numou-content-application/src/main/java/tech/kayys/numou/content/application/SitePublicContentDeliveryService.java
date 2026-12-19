package tech.kayys.numou.content.application;

import tech.kayys.numou.content.spi.ResolvedContentSite;
import tech.kayys.numou.content.spi.SitePublicContent;
import tech.kayys.numou.content.spi.SitePublicContentRepository;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

/** Public delivery resolves the tenant/site from a verified host before querying content. */
public final class SitePublicContentDeliveryService {
    private final SiteDomainResolutionService sites;
    private final SitePublicContentRepository content;
    private final LocaleFallbackPolicy locales;
    public SitePublicContentDeliveryService(SiteDomainResolutionService sites,
            SitePublicContentRepository content, LocaleFallbackPolicy locales) {
        this.sites=Objects.requireNonNull(sites); this.content=Objects.requireNonNull(content);
        this.locales=Objects.requireNonNull(locales);
    }
    public Optional<PublishedSiteResponse> findByHostLocaleSlug(
            String host, String requestedLocale, String slug) {
        if (slug == null || slug.isBlank() || slug.length() > 500)
            throw new IllegalArgumentException("slug must contain 1..500 characters");
        String normalizedRequested = locales.normalize(requestedLocale);
        Optional<ResolvedContentSite> resolved = sites.resolve(host);
        if (resolved.isEmpty()) return Optional.empty();
        ResolvedContentSite site = resolved.get();
        var candidates = locales.candidates(normalizedRequested, site.defaultLocale());
        return content.findPublishedBySiteLocaleSlug(
                site.tenantId(), site.siteId(), normalizedRequested, candidates, slug)
                .map(snapshot -> new PublishedSiteResponse(snapshot, etag(snapshot)));
    }
    private String etag(SitePublicContent content) {
        try {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            update(digest,content.siteId().toString()); update(digest,content.contentId());
            update(digest,Integer.toString(content.revisionNumber()));
            update(digest,content.requestedLocale()); update(digest,content.resolvedLocale());
            update(digest,content.slug()); update(digest,content.title()); update(digest,content.body());
            update(digest,content.publishedAt().toString());
            return "\"" + HexFormat.of().formatHex(digest.digest()) + "\"";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime",impossible);
        }
    }
    private void update(MessageDigest digest,String value) {
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
    public record PublishedSiteResponse(SitePublicContent content,String etag) {
        public PublishedSiteResponse { Objects.requireNonNull(content); Objects.requireNonNull(etag); }
    }
}
