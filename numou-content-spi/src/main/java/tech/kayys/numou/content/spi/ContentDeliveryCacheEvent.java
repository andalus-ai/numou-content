package tech.kayys.numou.content.spi;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ContentDeliveryCacheEvent(UUID eventId, String contentId, String oldSlug, String newSlug,
        Integer oldRevisionNumber, Integer newRevisionNumber, String reason, Instant createdAt) {
    public ContentDeliveryCacheEvent {
        Objects.requireNonNull(eventId); Objects.requireNonNull(contentId);
        Objects.requireNonNull(reason); Objects.requireNonNull(createdAt);
    }
}
