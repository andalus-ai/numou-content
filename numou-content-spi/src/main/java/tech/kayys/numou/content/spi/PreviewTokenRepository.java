package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Stores only token digests; plaintext preview tokens must never be persisted. */
public interface PreviewTokenRepository {
    void create(TenantId tenantId, UUID tokenId, String tokenDigest, String contentId,
                int revisionNumber, Instant expiresAt, Instant createdAt);

    /** Creates a site/locale-bound grant. Implementations must fail closed if unsupported. */
    default void createScoped(TenantId tenantId, UUID siteId, String localeTag,
            UUID tokenId, String tokenDigest, String contentId, int revisionNumber,
            Instant expiresAt, Instant createdAt) {
        throw new UnsupportedOperationException("Site-scoped preview grants are not supported");
    }

    Optional<PreviewGrant> findActive(TenantId tenantId, String tokenDigest, Instant now);
    boolean revoke(TenantId tenantId, UUID tokenId, Instant revokedAt);
}
