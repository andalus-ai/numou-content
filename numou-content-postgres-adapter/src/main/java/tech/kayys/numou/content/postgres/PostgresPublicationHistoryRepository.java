package tech.kayys.numou.content.postgres;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicationHistoryEntry;
import tech.kayys.numou.content.spi.PublicationHistoryRepository;

/** PostgreSQL reader for append-only, tenant-scoped publication audit facts. */
public final class PostgresPublicationHistoryRepository implements PublicationHistoryRepository {
    private static final String BASE = "SELECT tenant_id,event_id,content_id,site_id,locale_tag,action,"
            + "published_revision_number,public_slug,actor_id,correlation_id,occurred_at "
            + "FROM content_publication_history WHERE tenant_id=? AND content_id=? AND site_id=? AND locale_tag=? ";
    private final DataSource dataSource;

    public PostgresPublicationHistoryRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public List<PublicationHistoryEntry> listByTarget(TenantId tenantId, ContentId contentId,
            UUID siteId, String localeTag, java.time.Instant beforeOccurredAt, UUID beforeEventId, int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("limit must be between 1 and 100");
        boolean paged = beforeOccurredAt != null;
        String sql = BASE + (paged ? "AND (occurred_at,event_id) < (?,?) " : "")
                + "ORDER BY occurred_at DESC,event_id DESC LIMIT ?";
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            int i = 1;
            p.setObject(i++, tenantId.value()); p.setObject(i++, contentId.value());
            p.setObject(i++, siteId); p.setString(i++, localeTag);
            if (paged) { p.setTimestamp(i++, Timestamp.from(beforeOccurredAt)); p.setObject(i++, beforeEventId); }
            p.setInt(i, limit);
            try (ResultSet r = p.executeQuery()) {
                List<PublicationHistoryEntry> rows = new ArrayList<>();
                while (r.next()) rows.add(new PublicationHistoryEntry(
                        new TenantId(r.getObject("tenant_id", UUID.class)),
                        r.getObject("event_id", UUID.class),
                        new ContentId(r.getObject("content_id", UUID.class)),
                        r.getObject("site_id", UUID.class), r.getString("locale_tag"),
                        PublicationHistoryEntry.Action.valueOf(r.getString("action")),
                        r.getInt("published_revision_number"), r.getString("public_slug"),
                        r.getString("actor_id"), r.getString("correlation_id"),
                        r.getTimestamp("occurred_at").toInstant()));
                return List.copyOf(rows);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to list publication history (SQLState=" + e.getSQLState() + ")", e);
        }
    }
}
