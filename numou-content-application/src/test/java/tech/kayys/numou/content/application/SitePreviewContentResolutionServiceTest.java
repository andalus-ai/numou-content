package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SitePreviewContentResolutionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-25T00:00:00Z");

    @Test void resolvesOnlyExactSiteAndLocaleScopedGrantAndExactRevision() {
        TenantId tenant = new TenantId(UUID.randomUUID());
        UUID siteId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        var sites = new SiteDomainResolutionService(host -> {
            assertEquals("preview.example.com", host);
            return Optional.of(new ResolvedContentSite(tenant, siteId, "news", "en"));
        });
        var grants = new InMemoryTokens(new PreviewGrant(UUID.randomUUID(), contentId.toString(), 7,
                NOW.plusSeconds(300), siteId, "id-id"));
        var repository = new RecordingContentRepository();
        var service = new SitePreviewContentResolutionService(sites,
                new PreviewTokenService(grants, Clock.fixed(NOW, ZoneOffset.UTC)),
                repository, new LocaleFallbackPolicy());

        var result = service.resolve("PREVIEW.EXAMPLE.COM", "id-ID", "a".repeat(43)).orElseThrow();

        assertEquals(contentId.toString(), result.contentId());
        assertEquals(7, result.revisionNumber());
        assertEquals(siteId, repository.siteId);
        assertEquals(tenant, repository.tenantId);
        assertEquals(tenant, grants.lookedUpTenant);
        assertEquals(contentId.toString(), repository.contentId);
        assertEquals(7, repository.revisionNumber);
        assertEquals(List.of("id-id", "id", "en"), repository.localeCandidates);
    }

    @Test void rejectsGenericGrantAndDoesNotReadContent() {
        TenantId tenant = new TenantId(UUID.randomUUID());
        var service = service(tenant, UUID.randomUUID(),
                new PreviewGrant(UUID.randomUUID(), UUID.randomUUID().toString(), 1, NOW.plusSeconds(60)),
                new RecordingContentRepository());
        assertTrue(service.resolve("preview.example.com", "en", "a".repeat(43)).isEmpty());
    }

    @Test void rejectsMismatchedSiteAndLocaleBeforeContentRead() {
        TenantId tenant = new TenantId(UUID.randomUUID());
        UUID actualSite = UUID.randomUUID();
        var repository = new RecordingContentRepository();
        var wrongSite = service(tenant, actualSite,
                new PreviewGrant(UUID.randomUUID(), UUID.randomUUID().toString(), 1,
                        NOW.plusSeconds(60), UUID.randomUUID(), "en"), repository);
        assertTrue(wrongSite.resolve("preview.example.com", "en", "a".repeat(43)).isEmpty());
        assertNull(repository.siteId);

        var wrongLocale = service(tenant, actualSite,
                new PreviewGrant(UUID.randomUUID(), UUID.randomUUID().toString(), 1,
                        NOW.plusSeconds(60), actualSite, "id"), repository);
        assertTrue(wrongLocale.resolve("preview.example.com", "en", "a".repeat(43)).isEmpty());
        assertNull(repository.siteId);
    }

    @Test void unknownHostAndInvalidTokenDoNotReadContent() {
        TenantId tenant = new TenantId(UUID.randomUUID());
        var repository = new RecordingContentRepository();
        var service = service(tenant, UUID.randomUUID(),
                new PreviewGrant(UUID.randomUUID(), UUID.randomUUID().toString(), 1,
                        NOW.plusSeconds(60), UUID.randomUUID(), "en"), repository);
        assertTrue(service.resolve("unknown.example.com", "en", "a".repeat(43)).isEmpty());
        assertTrue(service.resolve("preview.example.com", "en", "bad").isEmpty());
        assertNull(repository.siteId);
    }

    private SitePreviewContentResolutionService service(TenantId tenant, UUID resolvedSite,
            PreviewGrant grant, RecordingContentRepository repository) {
        return new SitePreviewContentResolutionService(
                new SiteDomainResolutionService(host -> "preview.example.com".equals(host)
                        ? Optional.of(new ResolvedContentSite(tenant, resolvedSite, "preview", "en"))
                        : Optional.empty()),
                new PreviewTokenService(new InMemoryTokens(grant), Clock.fixed(NOW, ZoneOffset.UTC)),
                repository, new LocaleFallbackPolicy());
    }

    private static final class InMemoryTokens implements PreviewTokenRepository {
        private final PreviewGrant grant;
        TenantId lookedUpTenant;
        InMemoryTokens(PreviewGrant grant) { this.grant = grant; }
        public void create(TenantId t, UUID id, String d, String c, int r, Instant e, Instant n) {}
        public Optional<PreviewGrant> findActive(TenantId t, String d, Instant now) {
            lookedUpTenant = t;
            return grant.expiresAt().isAfter(now) ? Optional.of(grant) : Optional.empty();
        }
        public boolean revoke(TenantId t, UUID id, Instant at) { return false; }
    }

    private static final class RecordingContentRepository implements SitePreviewContentRepository {
        TenantId tenantId; UUID siteId; String contentId; int revisionNumber; List<String> localeCandidates;
        public Optional<SitePreviewContent> findRevision(TenantId tenant, UUID site,
                String requested, List<String> candidates, String content, int revision) {
            tenantId = tenant; siteId = site; contentId = content; revisionNumber = revision;
            localeCandidates = candidates;
            return Optional.of(new SitePreviewContent(site, content, revision, requested,
                    candidates.get(0), "Preview title", "Preview body"));
        }
    }
}
