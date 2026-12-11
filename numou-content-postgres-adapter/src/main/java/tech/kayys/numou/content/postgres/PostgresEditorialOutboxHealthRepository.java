package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.EditorialOutboxHealth;
import tech.kayys.numou.content.spi.EditorialOutboxHealthRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.Objects;

/** PostgreSQL operational summary. Every query is constrained by tenant_id. */
public final class PostgresEditorialOutboxHealthRepository implements EditorialOutboxHealthRepository {
    private static final String SQL = """
        SELECT
            count(*) FILTER (WHERE published_at IS NULL AND dead_lettered_at IS NULL
                AND available_at <= ? AND (lease_until IS NULL OR lease_until <= ?)) AS pending,
            count(*) FILTER (WHERE published_at IS NULL AND dead_lettered_at IS NULL
                AND lease_until > ?) AS leased,
            count(*) FILTER (WHERE dead_lettered_at IS NOT NULL) AS dead_lettered,
            min(created_at) FILTER (WHERE published_at IS NULL AND dead_lettered_at IS NULL) AS oldest_pending_at
        FROM content_editorial_outbox
        WHERE tenant_id = ?
        """;
    private final DataSource dataSource;
    public PostgresEditorialOutboxHealthRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }
    @Override public EditorialOutboxHealth summarize(TenantId tenantId, Instant asOf) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(asOf, "asOf");
        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(SQL)) {
            Timestamp now = Timestamp.from(asOf);
            statement.setTimestamp(1, now); statement.setTimestamp(2, now); statement.setTimestamp(3, now); statement.setObject(4, tenantId.value());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return EditorialOutboxHealth.empty();
                Timestamp oldest = result.getTimestamp("oldest_pending_at");
                return new EditorialOutboxHealth(result.getLong("pending"), result.getLong("leased"),
                        result.getLong("dead_lettered"), oldest == null ? null : oldest.toInstant());
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to summarize editorial outbox (SQLState="
                    + failure.getSQLState() + ")", failure);
        }
    }
}
