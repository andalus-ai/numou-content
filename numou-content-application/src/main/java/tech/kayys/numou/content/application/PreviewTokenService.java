package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PreviewGrant;
import tech.kayys.numou.content.spi.PreviewTokenRepository;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Issues opaque, short-lived, tenant-bound preview credentials; only SHA-256 digests are stored. */
public final class PreviewTokenService {
    private static final Duration MAX_TTL = Duration.ofHours(24);
    private final PreviewTokenRepository repository;
    private final Clock clock;
    private final SecureRandom random;
    private final LocaleFallbackPolicy localePolicy = new LocaleFallbackPolicy();

    public PreviewTokenService(PreviewTokenRepository repository, Clock clock) {
        this(repository, clock, new SecureRandom());
    }
    PreviewTokenService(PreviewTokenRepository repository, Clock clock, SecureRandom random) {
        this.repository=Objects.requireNonNull(repository); this.clock=Objects.requireNonNull(clock);
        this.random=Objects.requireNonNull(random);
    }
    public IssuedPreviewToken issue(TenantId tenantId, String contentId, int revisionNumber, Duration ttl) {
        return issueInternal(tenantId, null, null, contentId, revisionNumber, ttl);
    }
    /** Issues a preview credential constrained to one tenant-owned site and normalized locale. */
    public IssuedPreviewToken issue(TenantId tenantId, UUID siteId, String localeTag,
            String contentId, int revisionNumber, Duration ttl) {
        Objects.requireNonNull(siteId, "siteId");
        String normalizedLocale = localePolicy.normalize(localeTag);
        return issueInternal(tenantId, siteId, normalizedLocale, contentId, revisionNumber, ttl);
    }
    private IssuedPreviewToken issueInternal(TenantId tenantId, UUID siteId, String localeTag,
            String contentId, int revisionNumber, Duration ttl) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(contentId); Objects.requireNonNull(ttl);
        if(contentId.isBlank() || revisionNumber<1) throw new IllegalArgumentException("Invalid preview target");
        if(ttl.compareTo(Duration.ofSeconds(1))<0 || ttl.compareTo(MAX_TTL)>0)
            throw new IllegalArgumentException("Preview token TTL must be between 1 second and 24 hours");
        byte[] bytes=new byte[32]; random.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now=clock.instant(), expires=now.plus(ttl);
        UUID id=UUID.randomUUID();
        if (siteId == null) {
            repository.create(tenantId,id,digest(token),contentId,revisionNumber,expires,now);
        } else {
            repository.createScoped(tenantId,siteId,localeTag,id,digest(token),contentId,revisionNumber,expires,now);
        }
        return new IssuedPreviewToken(id,token,expires);
    }
    public Optional<PreviewGrant> resolve(TenantId tenantId, String token) {
        Objects.requireNonNull(tenantId);
        if(token==null || token.length()!=43) return Optional.empty();
        return repository.findActive(tenantId,digest(token),clock.instant());
    }
    public boolean revoke(TenantId tenantId, UUID tokenId) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(tokenId);
        return repository.revoke(tenantId,tokenId,clock.instant());
    }
    private String digest(String token) {
        try { return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(java.nio.charset.StandardCharsets.US_ASCII))); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public record IssuedPreviewToken(UUID tokenId,String token,Instant expiresAt) {}
}
