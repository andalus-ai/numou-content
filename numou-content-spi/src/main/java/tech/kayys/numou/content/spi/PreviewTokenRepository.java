package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Stores only token digests; plaintext preview tokens must never be persisted. */
public interface PreviewTokenRepository {
    void create(TenantId tenantId, UUID tokenId, String tokenDigest, String contentId,
                int revisionNumber, Instant expiresAt, Instant createdAt);
    Optional<PreviewGrant> findActive(TenantId tenantId, String tokenDigest, Instant now);
    boolean revoke(TenantId tenantId, UUID tokenId, Instant revokedAt);
}
