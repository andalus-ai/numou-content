package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ContentDeliveryCacheOutboxRepository {
    List<ContentDeliveryCacheEvent> claim(TenantId tenantId, UUID workerId, Instant now, Duration lease, int limit);
    boolean markDelivered(TenantId tenantId, UUID eventId, UUID workerId, Instant deliveredAt);
    boolean retry(TenantId tenantId, UUID eventId, UUID workerId, Instant availableAt, String safeError);
}
