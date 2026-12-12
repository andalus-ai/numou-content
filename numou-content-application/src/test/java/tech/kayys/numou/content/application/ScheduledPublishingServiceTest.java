package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ScheduledPublishingRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ScheduledPublishingServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-12T04:00:00Z");
    static final class FakeRepository implements ScheduledPublishingRepository {
        TenantId tenant; ContentId content; int revision; Instant publishAt; int dueCount; boolean allow = true;
        public boolean schedule(TenantId t, ContentId c, int r, Instant at, Instant updated) {
            tenant=t; content=c; revision=r; publishAt=at; return allow;
        }
        public boolean cancel(TenantId t, ContentId c, Instant updated) { tenant=t; content=c; return allow; }
        public int publishDue(Instant now, int limit) { return dueCount; }
    }
    private ScheduledPublishingService service(FakeRepository repository) {
        return new ScheduledPublishingService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }
    @Test void schedulesAtAnExactRevisionForTheAuthenticatedTenant() {
        var repository=new FakeRepository(); var service=service(repository);
        var tenant=new TenantId(UUID.randomUUID()); var content=new ContentId(UUID.randomUUID());
        Instant at=NOW.plusSeconds(600);
        service.schedule(tenant,content,4,at);
        assertEquals(tenant,repository.tenant); assertEquals(content,repository.content);
        assertEquals(4,repository.revision); assertEquals(at,repository.publishAt);
    }
    @Test void rejectsPastAndImmediatePublicationTimes() {
        var service=service(new FakeRepository()); var tenant=new TenantId(UUID.randomUUID());
        var content=new ContentId(UUID.randomUUID());
        assertThrows(IllegalArgumentException.class,()->service.schedule(tenant,content,1,NOW));
        assertThrows(IllegalArgumentException.class,()->service.schedule(tenant,content,1,NOW.minusSeconds(1)));
    }
    @Test void rejectsStaleOrNonApprovedSchedulingRequests() {
        var repository=new FakeRepository(); repository.allow=false;
        var service=service(repository);
        assertThrows(IllegalStateException.class,()->service.schedule(new TenantId(UUID.randomUUID()),
                new ContentId(UUID.randomUUID()),2,NOW.plusSeconds(60)));
    }
    @Test void validatesBatchSizeAndReturnsRepositoryPublicationCount() {
        var repository=new FakeRepository(); repository.dueCount=3;
        var service=service(repository);
        assertEquals(3,service.publishDue(25));
        assertThrows(IllegalArgumentException.class,()->service.publishDue(0));
        assertThrows(IllegalArgumentException.class,()->service.publishDue(501));
    }
}
