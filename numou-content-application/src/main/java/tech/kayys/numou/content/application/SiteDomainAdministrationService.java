package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteDomainAdministrationRepository;
import tech.kayys.numou.content.spi.DnsTxtResolver;
import tech.kayys.numou.content.spi.DomainVerificationChallenge;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Manages tenant-owned custom domains using DNS TXT proof of control. */
public final class SiteDomainAdministrationService {
    private static final Duration MAX_TTL = Duration.ofHours(24);
    private static final String CHALLENGE_LABEL = "_numou-content-challenge";
    private final ContentSiteDomainAdministrationRepository repository;
    private final DnsTxtResolver dns;
    private final Clock clock;
    private final SecureRandom random;

    public SiteDomainAdministrationService(ContentSiteDomainAdministrationRepository repository,
            DnsTxtResolver dns, Clock clock) {
        this(repository, dns, clock, new SecureRandom());
    }

    SiteDomainAdministrationService(ContentSiteDomainAdministrationRepository repository,
            DnsTxtResolver dns, Clock clock, SecureRandom random) {
        this.repository = Objects.requireNonNull(repository);
        this.dns = Objects.requireNonNull(dns);
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
    }

    /** Registers a globally reserved hostname and returns the one-time TXT proof value. */
    public DomainChallenge register(TenantId tenantId, UUID siteId, String hostname, Duration ttl) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId); Objects.requireNonNull(ttl);
        String normalized = SiteDomainResolutionService.normalizeHost(hostname);
        if (normalized.length() > 220)
            throw new IllegalArgumentException("Hostname is too long for the verification TXT record");
        validateTtl(ttl);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        if (!repository.registerPending(tenantId, siteId, normalized, digest(token), expiresAt, now))
            throw new IllegalStateException("Hostname is already reserved");
        return new DomainChallenge(normalized, CHALLENGE_LABEL + "." + normalized, token, expiresAt);
    }

    /** Resolves DNS outside persistence transactions and verifies only the current unexpired challenge. */
    public boolean verify(TenantId tenantId, UUID siteId, String hostname) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        String normalized = SiteDomainResolutionService.normalizeHost(hostname);
        Instant now = clock.instant();
        DomainVerificationChallenge challenge = repository
                .findPending(tenantId, siteId, normalized, now).orElse(null);
        if (challenge == null) return false;
        List<String> values = dns.resolveTxt(CHALLENGE_LABEL + "." + normalized);
        if (values == null || values.stream().noneMatch(value -> matches(value, challenge.tokenDigest())))
            return false;
        return repository.markVerified(tenantId, siteId, normalized, challenge.tokenDigest(), now);
    }

    public boolean deactivate(TenantId tenantId, UUID siteId, String hostname) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        return repository.deactivate(tenantId, siteId, SiteDomainResolutionService.normalizeHost(hostname));
    }

    private void validateTtl(Duration ttl) {
        if (ttl.compareTo(Duration.ofSeconds(60)) < 0 || ttl.compareTo(MAX_TTL) > 0)
            throw new IllegalArgumentException("Domain challenge TTL must be between 60 seconds and 24 hours");
    }

    private boolean matches(String value, String expectedDigest) {
        if (value == null) return false;
        try {
            byte[] actual = MessageDigest.getInstance("SHA-256")
                    .digest(value.trim().getBytes(StandardCharsets.US_ASCII));
            byte[] expected = Base64.getDecoder().decode(expectedDigest);
            return MessageDigest.isEqual(actual, expected);
        } catch (IllegalArgumentException | NoSuchAlgorithmException invalid) {
            return false;
        }
    }

    private String digest(String token) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }

    public record DomainChallenge(String hostname, String txtRecordName, String txtRecordValue,
            Instant expiresAt) {
        public DomainChallenge {
            Objects.requireNonNull(hostname); Objects.requireNonNull(txtRecordName);
            Objects.requireNonNull(txtRecordValue); Objects.requireNonNull(expiresAt);
        }
    }
}
