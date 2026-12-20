package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SitePublicContentDeliveryServiceTest {
    @Test void resolvesTenantFromHostAndRequestsOrderedLocaleFallback() {
        var tenant=new TenantId(UUID.randomUUID());var siteId=UUID.randomUUID();
        class SiteRepo implements ContentSiteDomainRepository {
            public Optional<ResolvedContentSite> findActiveSiteByVerifiedHostname(String host) {
                assertEquals("news.example.com",host);
                return Optional.of(new ResolvedContentSite(tenant,siteId,"news","en"));
            }
        }
        class ContentRepo implements SitePublicContentRepository {
            TenantId actualTenant; UUID actualSite; List<String> candidates;
            public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(
                    TenantId t,UUID s,String requested,List<String> fallback,String slug) {
                actualTenant=t;actualSite=s;candidates=fallback;
                return Optional.of(new SitePublicContent(s,"content-1",4,requested,"id",
                    slug,"Judul","Isi",Instant.EPOCH));
            }
        }
        var content=new ContentRepo();
        var service=new SitePublicContentDeliveryService(new SiteDomainResolutionService(new SiteRepo()),
            content,new LocaleFallbackPolicy());
        var result=service.findByHostLocaleSlug("NEWS.EXAMPLE.COM","id-ID","berita").orElseThrow();
        assertEquals(tenant,content.actualTenant);assertEquals(siteId,content.actualSite);
        assertEquals(List.of("id-id","id","en"),content.candidates);
        assertEquals("id",result.content().resolvedLocale());
        assertTrue(result.etag().matches("\\\"[0-9a-f]{64}\\\""));
    }
    @Test void unknownHostDoesNotQueryPublicContent() {
        var content=new SitePublicContentRepository() {
            public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(
                    TenantId t,UUID s,String l,List<String> c,String slug) {
                fail("content lookup must not run for an unknown host");return Optional.empty();
            }
        };
        var service=new SitePublicContentDeliveryService(
            new SiteDomainResolutionService(host->Optional.empty()),content,new LocaleFallbackPolicy());
        assertTrue(service.findByHostLocaleSlug("unknown.example","id","slug").isEmpty());
    }
}
