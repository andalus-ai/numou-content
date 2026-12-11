package tech.kayys.numou.content.spi;

import java.time.Instant;

/** Tenant-scoped operational view of editorial workflow delivery. */
public record EditorialOutboxHealth(long pending, long leased, long deadLettered, Instant oldestPendingAt) {
    public EditorialOutboxHealth {
        if (pending < 0 || leased < 0 || deadLettered < 0) {
            throw new IllegalArgumentException("Outbox counts cannot be negative");
        }
    }
    public static EditorialOutboxHealth empty() { return new EditorialOutboxHealth(0, 0, 0, null); }
}
