package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ScheduledPublishingRepository;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;

/** PostgreSQL implementation; due publication and outbox insertion share one transaction. */
public final class PostgresScheduledPublishingRepository implements ScheduledPublishingRepository {
    private final DataSource dataSource;

    public PostgresScheduledPublishingRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override public boolean schedule(TenantId tenantId, ContentId contentId, int expectedRevision,
            Instant publishAt, Instant updatedAt) {
        String sql = "UPDATE content_entry SET status='SCHEDULED',scheduled_at=?,updated_at=? "
                + "WHERE tenant_id=? AND content_id=? AND status='APPROVED' AND current_revision=?";
        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(publishAt));
            statement.setTimestamp(2, Timestamp.from(updatedAt));
            statement.setObject(3, tenantId.value());
            statement.setObject(4, contentId.value());
            statement.setInt(5, expectedRevision);
            return statement.executeUpdate() == 1;
        } catch (SQLException failure) { throw failure("schedule content", failure); }
    }

    @Override public boolean cancel(TenantId tenantId, ContentId contentId, Instant updatedAt) {
        String sql = "UPDATE content_entry SET status='APPROVED',scheduled_at=NULL,updated_at=? "
                + "WHERE tenant_id=? AND content_id=? AND status='SCHEDULED'";
        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(updatedAt));
            statement.setObject(2, tenantId.value());
            statement.setObject(3, contentId.value());
            return statement.executeUpdate() == 1;
        } catch (SQLException failure) { throw failure("cancel scheduled publication", failure); }
    }

    @Override public int publishDue(Instant now, int limit) {
        if (limit < 1 || limit > 500) throw new IllegalArgumentException("Batch limit must be between 1 and 500");
        String sql = """
            WITH due AS (
                SELECT tenant_id, content_id
                  FROM content_entry
                 WHERE status = 'SCHEDULED' AND scheduled_at <= ?
                 ORDER BY scheduled_at, tenant_id, content_id
                 FOR UPDATE SKIP LOCKED
                 LIMIT ?
            ), published AS (
                UPDATE content_entry entry
                   SET status = 'PUBLISHED', scheduled_at = NULL, published_at = ?, updated_at = ?,
                       published_revision_number = entry.current_revision, public_slug = revision.slug
                  FROM due
                  JOIN content_revision revision
                    ON revision.tenant_id = due.tenant_id
                   AND revision.content_id = due.content_id
                   AND revision.revision_number = (
                       SELECT current_revision FROM content_entry current_entry
                        WHERE current_entry.tenant_id = due.tenant_id
                          AND current_entry.content_id = due.content_id
                   )
                 WHERE entry.tenant_id = due.tenant_id AND entry.content_id = due.content_id
                   AND entry.status = 'SCHEDULED'
                RETURNING entry.tenant_id, entry.content_id, entry.current_revision, entry.published_at
            ), events AS (
                INSERT INTO content_publishing_outbox
                    (tenant_id, event_id, content_id, revision_number, event_type, payload, created_at)
                SELECT tenant_id, gen_random_uuid(), content_id, current_revision, 'CONTENT_PUBLISHED',
                       jsonb_build_object('tenantId', tenant_id, 'contentId', content_id,
                                          'revision', current_revision, 'publishedAt', published_at), published_at
                  FROM published
                RETURNING event_id
            )
            SELECT count(*) FROM events
            """;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                Timestamp timestamp = Timestamp.from(now);
                statement.setTimestamp(1, timestamp);
                statement.setInt(2, limit);
                statement.setTimestamp(3, timestamp);
                statement.setTimestamp(4, timestamp);
                try (ResultSet result = statement.executeQuery()) {
                    int count = result.next() ? result.getInt(1) : 0;
                    connection.commit();
                    return count;
                }
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        } catch (SQLException failure) { throw failure("publish due content", failure); }
    }

    private IllegalStateException failure(String operation, SQLException failure) {
        return new IllegalStateException("Unable to " + operation + " (SQLState=" + failure.getSQLState() + ")", failure);
    }
}
