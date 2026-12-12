package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;

/** Atomic persistence boundary for scheduling and publishing approved content. */
public interface ScheduledPublishingRepository {
    boolean schedule(TenantId tenantId, ContentId contentId, int expectedRevision, Instant publishAt, Instant updatedAt);
    boolean cancel(TenantId tenantId, ContentId contentId, Instant updatedAt);
    /** Publishes at most limit due entries and appends one durable event per publication in the same transaction. */
    int publishDue(Instant now, int limit);
}
