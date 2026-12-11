package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.EditorialOutboxHealth;
import tech.kayys.numou.content.spi.EditorialOutboxHealthRepository;
import java.time.Clock;
import java.util.Objects;

/** Exposes delivery health for the caller's tenant without returning event payloads. */
public final class EditorialOutboxHealthService {
    private final EditorialOutboxHealthRepository repository;
    private final Clock clock;
    public EditorialOutboxHealthService(EditorialOutboxHealthRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }
    public EditorialOutboxHealth summarize(TenantId tenantId) {
        return repository.summarize(Objects.requireNonNull(tenantId, "tenantId"), clock.instant());
    }
}
