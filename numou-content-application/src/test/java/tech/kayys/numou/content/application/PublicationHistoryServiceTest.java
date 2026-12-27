package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicationHistoryEntry;
import tech.kayys.numou.content.spi.PublicationHistoryRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PublicationHistoryServiceTest {
    static final class Fake implements PublicationHistoryRepository {
        TenantId tenant; ContentId content; UUID site; String locale; Instant before; UUID beforeId; int limit;
        public List<PublicationHistoryEntry> listByTarget(TenantId t, ContentId c, UUID s, String l,
                Instant b, UUID bId, int n) {
            tenant=t; content=c; site=s; locale=l; before=b; beforeId=bId; limit=n;
            return List.of(new PublicationHistoryEntry(t, UUID.randomUUID(), c, s, l,
                    PublicationHistoryEntry.Action.PUBLISHED, 4, "release", "editor-42", "corr-abc", Instant.EPOCH));
        }
    }

    @Test void scopesAndNormalizesHistoryQueryAndPreservesCursor() {
        var fake=new Fake(); var service=new PublicationHistoryService(fake,new LocaleFallbackPolicy());
        var tenant=new TenantId(UUID.randomUUID()); var content=ContentId.newId(); var site=UUID.randomUUID();
        var timestamp=Instant.parse("2026-01-01T00:00:00Z"); var event=UUID.randomUUID();
        var result=service.listByTarget(tenant,content,site,"id_ID",timestamp,event,25);
        assertEquals(1,result.size()); assertEquals("id-id",fake.locale);
        assertEquals(tenant,fake.tenant); assertEquals(content,fake.content); assertEquals(site,fake.site);
        assertEquals(timestamp,fake.before); assertEquals(event,fake.beforeId); assertEquals(25,fake.limit);
        assertEquals("editor-42",result.getFirst().actorId());
    }

    @Test void rejectsPartialCursorAndUnboundedPageSize() {
        var service=new PublicationHistoryService(new Fake(),new LocaleFallbackPolicy());
        var tenant=new TenantId(UUID.randomUUID()); var content=ContentId.newId(); var site=UUID.randomUUID();
        assertThrows(IllegalArgumentException.class,()->service.listByTarget(tenant,content,site,"en",Instant.EPOCH,null,10));
        assertThrows(IllegalArgumentException.class,()->service.listByTarget(tenant,content,site,"en",null,UUID.randomUUID(),10));
        assertThrows(IllegalArgumentException.class,()->service.listByTarget(tenant,content,site,"en",null,null,101));
    }
}
