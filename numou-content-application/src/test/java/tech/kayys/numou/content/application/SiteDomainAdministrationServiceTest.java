package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteDomainAdministrationRepository;
import tech.kayys.numou.content.spi.DomainVerificationChallenge;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SiteDomainAdministrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-25T00:00:00Z");

    static final class FakeRepository implements ContentSiteDomainAdministrationRepository {
        String hostname, digest;
        Instant expiresAt;
        boolean verified, deactivated, allowVerify = true;
        public boolean registerPending(TenantId tenant, UUID site, String host, String value,
                Instant expiry, Instant created) {
            hostname=host; digest=value; expiresAt=expiry; return true;
        }
        public boolean rotatePending(TenantId tenant, UUID site, String host, String value, Instant expiry) {
            if (!hostname.equals(host) || deactivated || verified) return false;
            digest=value; expiresAt=expiry; return true;
        }
        public Optional<DomainVerificationChallenge> findPending(TenantId tenant, UUID site,
                String host, Instant now) {
            if (!hostname.equals(host) || deactivated || verified || expiresAt == null || !expiresAt.isAfter(now))
                return Optional.empty();
            return Optional.of(new DomainVerificationChallenge(digest, expiresAt));
        }
        public boolean markVerified(TenantId tenant, UUID site, String host, String expected, Instant at) {
            if (!allowVerify || !digest.equals(expected)) return false;
            verified=true; return true;
        }
        public boolean deactivate(TenantId tenant, UUID site, String host) {
            if (!hostname.equals(host) || deactivated) return false;
            deactivated=true; return true;
        }
    }

    @Test void registersNormalizedHostnameAndReturnsOneTimeTxtProof() {
        var repo = new FakeRepository();
        var service = new SiteDomainAdministrationService(repo, name -> List.of(), fixedClock());
        var challenge = service.register(new TenantId(UUID.randomUUID()), UUID.randomUUID(),
                " News.Example.COM. ", Duration.ofHours(1));
        assertEquals("news.example.com", challenge.hostname());
        assertEquals("_numou-content-challenge.news.example.com", challenge.txtRecordName());
        assertEquals(43, challenge.txtRecordValue().length());
        assertNotEquals(challenge.txtRecordValue(), repo.digest);
        assertEquals(NOW.plus(Duration.ofHours(1)), challenge.expiresAt());
    }

    @Test void verifiesOnlyWhenDnsContainsCurrentChallengeAndUsesCompareAndSet() {
        var repo = new FakeRepository();
        var tenant = new TenantId(UUID.randomUUID());
        var site = UUID.randomUUID();
        var txtValues = new ArrayList<String>();
        var service = new SiteDomainAdministrationService(repo, name -> List.copyOf(txtValues), fixedClock());
        var challenge = service.register(tenant, site, "news.example.com", Duration.ofHours(1));
        txtValues.add(challenge.txtRecordValue());
        assertTrue(service.verify(tenant, site, "NEWS.EXAMPLE.COM"));
        assertTrue(repo.verified);
        assertEquals("_numou-content-challenge.news.example.com", challenge.txtRecordName());
        assertFalse(service.verify(tenant, site, "news.example.com"));
    }

    @Test void dnsMismatchAndExpiredChallengeDoNotVerify() {
        var repo = new FakeRepository();
        var tenant = new TenantId(UUID.randomUUID());
        var site = UUID.randomUUID();
        var mismatch = new SiteDomainAdministrationService(repo, name -> List.of("wrong"), fixedClock());
        mismatch.register(tenant, site, "news.example.com", Duration.ofMinutes(5));
        assertFalse(mismatch.verify(tenant, site, "news.example.com"));
        var expiredClock = Clock.fixed(NOW.plus(Duration.ofHours(2)), ZoneOffset.UTC);
        var expired = new SiteDomainAdministrationService(repo, name -> List.of("wrong"), expiredClock);
        assertFalse(expired.verify(tenant, site, "news.example.com"));
        assertFalse(repo.verified);
    }

    @Test void rotatingChallengeInvalidatesThePreviousTxtProof() {
        var repo = new FakeRepository();
        var tenant = new TenantId(UUID.randomUUID());
        var site = UUID.randomUUID();
        var txtValues = new ArrayList<String>();
        var service = new SiteDomainAdministrationService(repo, name -> List.copyOf(txtValues), fixedClock());
        var first = service.register(tenant, site, "news.example.com", Duration.ofHours(1));
        var second = service.rotateChallenge(tenant, site, "news.example.com", Duration.ofHours(1));
        txtValues.add(first.txtRecordValue());
        assertFalse(service.verify(tenant, site, "news.example.com"));
        txtValues.clear();
        txtValues.add(second.txtRecordValue());
        assertTrue(service.verify(tenant, site, "news.example.com"));
    }

    @Test void deactivationPreventsFurtherVerification() {
        var repo = new FakeRepository();
        var tenant = new TenantId(UUID.randomUUID());
        var site = UUID.randomUUID();
        var service = new SiteDomainAdministrationService(repo, name -> List.of("wrong"), fixedClock());
        service.register(tenant, site, "news.example.com", Duration.ofHours(1));
        assertTrue(service.deactivate(tenant, site, "news.example.com"));
        assertTrue(repo.deactivated);
        assertFalse(service.verify(tenant, site, "news.example.com"));
    }

    @Test void rejectsUnreasonablyShortAndLongChallengeTtls() {
        var service = new SiteDomainAdministrationService(new FakeRepository(), name -> List.of(), fixedClock());
        assertThrows(IllegalArgumentException.class, () -> service.register(
                new TenantId(UUID.randomUUID()), UUID.randomUUID(), "news.example.com", Duration.ofSeconds(10)));
        assertThrows(IllegalArgumentException.class, () -> service.register(
                new TenantId(UUID.randomUUID()), UUID.randomUUID(), "news.example.com", Duration.ofDays(2)));
    }

    private static Clock fixedClock() { return Clock.fixed(NOW, ZoneOffset.UTC); }
}
