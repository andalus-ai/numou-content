package tech.kayys.numou.content.spi;

import tech.kayys.numou.content.domain.TenantId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Tenant-scoped persistence port for custom-domain ownership and verification lifecycle. */
public interface ContentSiteDomainAdministrationRepository {
    /** Returns false when the hostname is already reserved by any site. */
    boolean registerPending(TenantId tenantId, UUID siteId, String hostname, String tokenDigest,
            Instant expiresAt, Instant createdAt);

    /** Replaces a pending/expired challenge without changing hostname ownership. */
    boolean rotatePending(TenantId tenantId, UUID siteId, String hostname, String tokenDigest,
            Instant expiresAt);

    Optional<DomainVerificationChallenge> findPending(TenantId tenantId, UUID siteId,
            String hostname, Instant now);

    /** Compare-and-set against the challenge digest so rotated challenges cannot verify stale requests. */
    boolean markVerified(TenantId tenantId, UUID siteId, String hostname, String expectedDigest,
            Instant verifiedAt);

    /** Deactivation preserves the hostname reservation and its audit identity. */
    boolean deactivate(TenantId tenantId, UUID siteId, String hostname);
}
