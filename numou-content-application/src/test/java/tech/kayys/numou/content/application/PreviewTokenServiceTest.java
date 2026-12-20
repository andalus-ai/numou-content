package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PreviewGrant;
import tech.kayys.numou.content.spi.PreviewTokenRepository;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PreviewTokenServiceTest {
    static final Instant NOW=Instant.parse("2026-12-12T12:00:00Z");
    static final class FakeRepository implements PreviewTokenRepository {
        TenantId tenant; UUID id; String digest; String content; int revision;
        Instant expires; Instant revoked; UUID siteId; String localeTag;
        public void create(TenantId t,UUID i,String d,String c,int r,Instant e,Instant created) {
            tenant=t;id=i;digest=d;content=c;revision=r;expires=e;siteId=null;localeTag=null;
        }
        public void createScoped(TenantId t,UUID s,String locale,UUID i,String d,String c,
                int r,Instant e,Instant created) {
            create(t,i,d,c,r,e,created);siteId=s;localeTag=locale;
        }
        public Optional<PreviewGrant> findActive(TenantId t,String d,Instant now) {
            if(!Objects.equals(tenant,t)||!Objects.equals(digest,d)||revoked!=null||!expires.isAfter(now))
                return Optional.empty();
            return Optional.of(new PreviewGrant(id,content,revision,expires,siteId,localeTag));
        }
        public boolean revoke(TenantId t,UUID i,Instant at) {
            if(!Objects.equals(tenant,t)||!Objects.equals(id,i)||revoked!=null||!expires.isAfter(at))return false;
            revoked=at;return true;
        }
    }
    @Test void issuesOpaqueTenantBoundRevisionBoundTokenAndPersistsOnlyDigest() {
        var repo=new FakeRepository();
        var service=new PreviewTokenService(repo,Clock.fixed(NOW,ZoneOffset.UTC));
        var tenant=new TenantId(UUID.randomUUID());
        var issued=service.issue(tenant,UUID.randomUUID().toString(),3,Duration.ofMinutes(10));
        assertEquals(43,issued.token().length());
        assertNotEquals(issued.token(),repo.digest);
        assertEquals(tenant,repo.tenant);
        assertEquals(NOW.plusSeconds(600),issued.expiresAt());
        var grant=service.resolve(tenant,issued.token()).orElseThrow();
        assertEquals(3,grant.revisionNumber());
        assertNull(grant.siteId());
    }
    @Test void issuesSiteAndLocaleScopedPreviewGrant() {
        var repo=new FakeRepository();
        var service=new PreviewTokenService(repo,Clock.fixed(NOW,ZoneOffset.UTC));
        var tenant=new TenantId(UUID.randomUUID());var site=UUID.randomUUID();
        var issued=service.issue(tenant,site,"id-ID",UUID.randomUUID().toString(),5,Duration.ofMinutes(5));
        var grant=service.resolve(tenant,issued.token()).orElseThrow();
        assertEquals(site,grant.siteId());
        assertEquals("id-id",grant.localeTag());
    }
    @Test void rejectsWrongTenantAndMalformedTokens() {
        var repo=new FakeRepository();
        var service=new PreviewTokenService(repo,Clock.fixed(NOW,ZoneOffset.UTC));
        var issued=service.issue(new TenantId(UUID.randomUUID()),UUID.randomUUID().toString(),1,Duration.ofMinutes(5));
        assertTrue(service.resolve(new TenantId(UUID.randomUUID()),issued.token()).isEmpty());
        assertTrue(service.resolve(repo.tenant,"bad").isEmpty());
    }
    @Test void supportsRevocationAndExpiry() {
        var repo=new FakeRepository();
        var service=new PreviewTokenService(repo,Clock.fixed(NOW,ZoneOffset.UTC));
        var tenant=new TenantId(UUID.randomUUID());
        var issued=service.issue(tenant,UUID.randomUUID().toString(),2,Duration.ofMinutes(1));
        assertTrue(service.revoke(tenant,issued.tokenId()));
        assertTrue(service.resolve(tenant,issued.token()).isEmpty());
        assertFalse(service.revoke(tenant,issued.tokenId()));
    }
    @Test void enforcesMaximumAndMinimumLifetime() {
        var service=new PreviewTokenService(new FakeRepository(),Clock.fixed(NOW,ZoneOffset.UTC));
        var tenant=new TenantId(UUID.randomUUID());
        assertThrows(IllegalArgumentException.class,()->service.issue(tenant,UUID.randomUUID().toString(),1,Duration.ofMillis(500)));
        assertThrows(IllegalArgumentException.class,()->service.issue(tenant,UUID.randomUUID().toString(),1,Duration.ofHours(25)));
    }
}
