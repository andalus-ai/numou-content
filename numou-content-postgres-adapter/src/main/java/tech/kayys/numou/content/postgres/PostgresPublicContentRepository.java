package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicContent;
import tech.kayys.numou.content.spi.PublicContentRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class PostgresPublicContentRepository implements PublicContentRepository {
    private static final String SQL = """
        SELECT entry.content_id, entry.published_revision_number, revision.slug,
               revision.title, revision.body, entry.published_at
          FROM content_entry entry
          JOIN content_revision revision
            ON revision.tenant_id = entry.tenant_id
           AND revision.content_id = entry.content_id
           AND revision.revision_number = entry.published_revision_number
         WHERE entry.tenant_id = ? AND entry.public_slug = ?
           AND entry.status = 'PUBLISHED'
           AND entry.published_revision_number IS NOT NULL
           AND entry.published_at IS NOT NULL
        """;
    private final DataSource dataSource;
    public PostgresPublicContentRepository(DataSource dataSource) { this.dataSource = Objects.requireNonNull(dataSource); }
    @Override public Optional<PublicContent> findPublishedBySlug(TenantId tenantId, String slug) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(slug);
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(SQL)) {
            p.setObject(1,tenantId.value()); p.setString(2,slug);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next()) return Optional.empty();
                return Optional.of(new PublicContent(r.getObject("content_id").toString(),
                    r.getInt("published_revision_number"),r.getString("slug"),r.getString("title"),
                    r.getString("body"),r.getTimestamp("published_at").toInstant()));
            }
        } catch(SQLException e) {
            throw new IllegalStateException("Unable to read published content (SQLState="+e.getSQLState()+")",e);
        }
    }
}
