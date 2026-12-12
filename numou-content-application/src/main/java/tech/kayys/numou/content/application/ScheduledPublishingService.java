package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ScheduledPublishingRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/** Schedules approved content and executes due publications using the durable repository boundary. */
public final class ScheduledPublishingService {
    private final ScheduledPublishingRepository repository;
    private final Clock clock;

    public ScheduledPublishingService(ScheduledPublishingRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    public void schedule(TenantId tenantId, ContentId contentId, int expectedRevision, Instant publishAt) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(contentId, "contentId");
        Objects.requireNonNull(publishAt, "publishAt");
        Instant now = clock.instant();
        if (expectedRevision < 1) throw new IllegalArgumentException("Expected revision must be positive");
        if (!publishAt.isAfter(now)) throw new IllegalArgumentException("Publication time must be in the future");
        if (!repository.schedule(tenantId, contentId, expectedRevision, publishAt, now)) {
            throw new IllegalStateException("Content is not approved at the expected revision or cannot be scheduled");
        }
    }

    public void cancel(TenantId tenantId, ContentId contentId) {
        if (!repository.cancel(Objects.requireNonNull(tenantId), Objects.requireNonNull(contentId), clock.instant())) {
            throw new IllegalStateException("Content is not scheduled or has already been published");
        }
    }

    public int publishDue(int limit) {
        if (limit < 1 || limit > 500) throw new IllegalArgumentException("Batch limit must be between 1 and 500");
        return repository.publishDue(clock.instant(), limit);
    }
}
