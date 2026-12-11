package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;

/** Read-only, tenant-scoped operational queries; never exposes payloads or other tenants. */
public interface EditorialOutboxHealthRepository {
    EditorialOutboxHealth summarize(TenantId tenantId, Instant asOf);
}
