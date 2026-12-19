package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteDomainRepository;
import tech.kayys.numou.content.spi.ResolvedContentSite;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SiteDomainResolutionServiceTest {
    @Test void normalizesHostAndUsesOnlyVerifiedDomainPort() {
        var tenant=new TenantId(UUID.randomUUID());var siteId=UUID.randomUUID();
        class Fake implements ContentSiteDomainRepository {
            String host;
            public Optional<ResolvedContentSite> findActiveSiteByVerifiedHostname(String value) {
                host=value;return Optional.of(new ResolvedContentSite(tenant,siteId,"news","id"));
            }
        }
        var repo=new Fake();var service=new SiteDomainResolutionService(repo);
        assertEquals(siteId,service.resolve(" News.Example.COM. ").orElseThrow().siteId());
        assertEquals("news.example.com",repo.host);
    }
    @Test void rejectsHostHeaderValuesThatAreNotHostnames() {
        var service=new SiteDomainResolutionService(host->Optional.empty());
        assertThrows(IllegalArgumentException.class,()->service.resolve("example.com:443"));
        assertThrows(IllegalArgumentException.class,()->service.resolve("example.com/path"));
        assertThrows(IllegalArgumentException.class,()->service.resolve("example..com"));\n        assertThrows(IllegalArgumentException.class,()->service.resolve("example.com.."));
    }
}
