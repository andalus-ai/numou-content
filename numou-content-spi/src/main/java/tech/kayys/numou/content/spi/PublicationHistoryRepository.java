package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;

/** Tenant-scoped, keyset-paginated read port for immutable publication history. */
public interface PublicationHistoryRepository {
    List<PublicationHistoryEntry> listByTarget(TenantId tenantId, ContentId contentId,
            UUID siteId, String localeTag, Instant beforeOccurredAt, UUID beforeEventId, int limit);
}
