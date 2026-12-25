package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;

/** Digest-only view of a pending domain verification challenge. */
public record DomainVerificationChallenge(String tokenDigest, Instant expiresAt) {
    public DomainVerificationChallenge {
        Objects.requireNonNull(tokenDigest, "tokenDigest");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
