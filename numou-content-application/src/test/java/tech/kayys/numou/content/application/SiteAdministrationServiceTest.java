package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSite;
import tech.kayys.numou.content.spi.ContentSiteRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SiteAdministrationServiceTest {
    private static final Instant NOW=Instant.parse("2026-12-26T00:00:00Z");
    static final class FakeRepository implements ContentSiteRepository {
        final Map<UUID,ContentSite> sites=new HashMap<>();
        TenantId owner;
        public boolean create(ContentSite site) {
            if(sites.containsKey(site.siteId())) return false;
            if(sites.values().stream().anyMatch(s->s.tenantId().equals(site.tenantId()) && s.siteKey().equals(site.siteKey()))) return false;
            sites.put(site.siteId(),site); return true;
        }
        public Optional<ContentSite> find(TenantId tenant,UUID id) {
            var s=sites.get(id); return s!=null && s.tenantId().equals(tenant)?Optional.of(s):Optional.empty();
        }
        public List<ContentSite> list(TenantId tenant,int limit) {
            return sites.values().stream().filter(s->s.tenantId().equals(tenant))
                    .sorted(Comparator.comparing(ContentSite::siteKey)).limit(limit).toList();
        }
        public boolean updateConfiguration(TenantId tenant,UUID id,String name,String locale) {
            var old=find(tenant,id).orElse(null); if(old==null||!old.active())return false;
            sites.put(id,new ContentSite(tenant,id,old.siteKey(),name,locale,true,old.createdAt(),NOW));
            return true;
        }
        public boolean deactivate(TenantId tenant,UUID id) {
            var old=find(tenant,id).orElse(null); if(old==null||!old.active())return false;
            sites.put(id,new ContentSite(tenant,id,old.siteKey(),old.displayName(),old.defaultLocale(),false,old.createdAt(),NOW));
            return true;
        }
    }
    private SiteAdministrationService service(FakeRepository repo) {
        return new SiteAdministrationService(repo,new LocaleFallbackPolicy(),Clock.fixed(NOW,ZoneOffset.UTC));
    }

    @Test void createsNormalizedTenantOwnedSite() {
        var repo=new FakeRepository(); var tenant=new TenantId(UUID.randomUUID()); var id=UUID.randomUUID();
        var site=service(repo).create(tenant,id," News-Site "," News Room ","en_US");
        assertEquals("news-site",site.siteKey());
        assertEquals("News Room",site.displayName());
        assertEquals("en-us",site.defaultLocale());
        assertEquals(tenant,site.tenantId());
        assertTrue(site.active());
    }

    @Test void rejectsDuplicateSiteKeyAndInvalidConfiguration() {
        var repo=new FakeRepository(); var tenant=new TenantId(UUID.randomUUID()); var service=service(repo);
        service.create(tenant,UUID.randomUUID(),"news","News","en");
        assertThrows(IllegalStateException.class,()->service.create(tenant,UUID.randomUUID(),"NEWS","Other","id"));
        assertThrows(IllegalArgumentException.class,()->service.create(tenant,UUID.randomUUID(),"bad key","Other","en"));
        assertThrows(IllegalArgumentException.class,()->service.create(tenant,UUID.randomUUID(),"blog"," ","en"));
        assertThrows(IllegalArgumentException.class,()->service.create(tenant,UUID.randomUUID(),"blog2","Blog","invalid_locale_tag!"));
    }

    @Test void readsAndListsOnlyWithinTenantWithBoundedLimit() {
        var repo=new FakeRepository(); var service=service(repo);
        var tenant=new TenantId(UUID.randomUUID()); var other=new TenantId(UUID.randomUUID());
        var site=service.create(tenant,UUID.randomUUID(),"news","News","en");
        service.create(other,UUID.randomUUID(),"news","Other News","id");
        assertTrue(service.find(tenant,site.siteId()).isPresent());
        assertTrue(service.find(other,site.siteId()).isEmpty());
        assertEquals(1,service.list(tenant,10).size());
        assertThrows(IllegalArgumentException.class,()->service.list(tenant,0));
        assertThrows(IllegalArgumentException.class,()->service.list(tenant,101));
    }

    @Test void configurationChangesDoNotChangeSiteIdentity() {
        var repo=new FakeRepository(); var service=service(repo); var tenant=new TenantId(UUID.randomUUID());
        var site=service.create(tenant,UUID.randomUUID(),"news","News","en");
        assertTrue(service.updateConfiguration(tenant,site.siteId(),"Newsroom","id-ID"));
        var updated=service.find(tenant,site.siteId()).orElseThrow();
        assertEquals(site.siteKey(),updated.siteKey());
        assertEquals("Newsroom",updated.displayName());
        assertEquals("id-id",updated.defaultLocale());
        assertFalse(service.updateConfiguration(new TenantId(UUID.randomUUID()),site.siteId(),"x","en"));
    }

    @Test void deactivationIsTerminalAndBlocksConfigurationChanges() {
        var repo=new FakeRepository(); var service=service(repo); var tenant=new TenantId(UUID.randomUUID());
        var site=service.create(tenant,UUID.randomUUID(),"news","News","en");
        assertTrue(service.deactivate(tenant,site.siteId()));
        assertFalse(service.deactivate(tenant,site.siteId()));
        assertFalse(service.updateConfiguration(tenant,site.siteId(),"Renamed","id"));
        assertFalse(service.find(tenant,site.siteId()).orElseThrow().active());
    }
}
