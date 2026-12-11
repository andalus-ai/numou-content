package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.EditorialOutboxHealth;
import tech.kayys.numou.content.spi.EditorialOutboxHealthRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class EditorialOutboxHealthServiceTest {
    @Test void delegatesTenantAndClockInstantToRepository() {
        TenantId tenant = new TenantId(UUID.randomUUID());
        Instant now = Instant.parse("2026-12-11T04:00:00Z");
        EditorialOutboxHealth expected = new EditorialOutboxHealth(3, 2, 1, Instant.parse("2026-12-11T03:00:00Z"));
        EditorialOutboxHealthRepository repository = (actualTenant, actualAsOf) -> {
            assertEquals(tenant, actualTenant); assertEquals(now, actualAsOf); return expected;
        };
        var service = new EditorialOutboxHealthService(repository, Clock.fixed(now, ZoneOffset.UTC));
        assertSame(expected, service.summarize(tenant));
    }
    @Test void healthSnapshotRejectsNegativeCounts() {
        assertThrows(IllegalArgumentException.class, () -> new EditorialOutboxHealth(-1, 0, 0, null));
    }
}
