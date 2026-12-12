package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicContent;
import tech.kayys.numou.content.spi.PublicContentRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PublicContentDeliveryServiceTest {
    static final class FakeRepository implements PublicContentRepository {
        TenantId tenant; String slug; Optional<PublicContent> result=Optional.empty();
        public Optional<PublicContent> findPublishedBySlug(TenantId t,String s){tenant=t;slug=s;return result;}
    }
    @Test void scopesPublishedLookupToTenantAndReturnsStrongEtag(){
        var repo=new FakeRepository();var service=new PublicContentDeliveryService(repo);
        var tenant=new TenantId(UUID.randomUUID());
        var content=new PublicContent("content-1",7,"release-notes","Release notes","Published body",
                Instant.parse("2026-12-12T04:00:00Z"));
        repo.result=Optional.of(content);
        var response=service.findBySlug(tenant,"release-notes").orElseThrow();
        assertEquals(tenant,repo.tenant);assertEquals("release-notes",repo.slug);
        assertSame(content,response.content());assertTrue(response.etag().matches("\"[0-9a-f]{64}\""));
    }
    @Test void etagChangesWhenPublishedRevisionChanges(){
        var repo=new FakeRepository();var service=new PublicContentDeliveryService(repo);
        var tenant=new TenantId(UUID.randomUUID());
        repo.result=Optional.of(new PublicContent("content-1",1,"slug","Title","Body",Instant.EPOCH));
        String first=service.findBySlug(tenant,"slug").orElseThrow().etag();
        repo.result=Optional.of(new PublicContent("content-1",2,"slug","Title","Body",Instant.EPOCH));
        assertNotEquals(first,service.findBySlug(tenant,"slug").orElseThrow().etag());
    }
    @Test void returnsEmptyAndRejectsInvalidSlugs(){
        var repo=new FakeRepository();var service=new PublicContentDeliveryService(repo);
        assertTrue(service.findBySlug(new TenantId(UUID.randomUUID()),"missing").isEmpty());
        assertThrows(IllegalArgumentException.class,()->service.findBySlug(new TenantId(UUID.randomUUID())," "));
        assertThrows(IllegalArgumentException.class,()->service.findBySlug(new TenantId(UUID.randomUUID()),"x".repeat(501)));
    }
}
