package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicContent;
import tech.kayys.numou.content.spi.PublicContentRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PublicContentDeliveryServiceTest {
    static final class FakeRepository implements PublicContentRepository {
        TenantId tenant;
        String slug;
        Optional<PublicContent> result = Optional.empty();
        @Override public Optional<PublicContent> findPublishedBySlug(TenantId tenantId, String requestedSlug) {
            tenant = tenantId; slug = requestedSlug; return result;
        }
    }

    @Test void delegatesUsingTheTrustedTenantAndExactSlug() {
        var repository = new FakeRepository();
        var service = new PublicContentDeliveryService(repository);
        var tenant = new TenantId(UUID.randomUUID());
        var content = new PublicContent("content-1", 7, "release-notes", "Release notes",
                "Published body", Instant.parse("2026-12-12T04:00:00Z"));
        repository.result = Optional.of(content);

        var response = service.findBySlug(tenant, "release-notes").orElseThrow();

        assertEquals(tenant, repository.tenant);
        assertEquals("release-notes", repository.slug);
        assertSame(content, response.content());
        assertTrue(response.etag().matches("\"[0-9a-f]{64}\""));
    }

    @Test void etagChangesWhenThePublishedRevisionChanges() {
        var repository = new FakeRepository();
        var service = new PublicContentDeliveryService(repository);
        var tenant = new TenantId(UUID.randomUUID());
        repository.result = Optional.of(new PublicContent("content-1", 7, "news", "Title",
                "Body", Instant.parse("2026-12-12T04:00:00Z")));
        String first = service.findBySlug(tenant, "news").orElseThrow().etag();
        repository.result = Optional.of(new PublicContent("content-1", 8, "news", "Title",
                "Body", Instant.parse("2026-12-12T04:00:00Z")));
        String second = service.findBySlug(tenant, "news").orElseThrow().etag();
        assertNotEquals(first, second);
    }

    @Test void returnsEmptyWhenNoPublishedContentExists() {
        var repository = new FakeRepository();
        var service = new PublicContentDeliveryService(repository);
        assertTrue(service.findBySlug(new TenantId(UUID.randomUUID()), "missing").isEmpty());
    }

    @Test void rejectsInvalidSlugsBeforeCallingRepository() {
        var repository = new FakeRepository();
        var service = new PublicContentDeliveryService(repository);
        var tenant = new TenantId(UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> service.findBySlug(tenant, " "));
        assertThrows(IllegalArgumentException.class, () -> service.findBySlug(tenant, "x".repeat(501)));
        assertNull(repository.tenant);
    }
}
