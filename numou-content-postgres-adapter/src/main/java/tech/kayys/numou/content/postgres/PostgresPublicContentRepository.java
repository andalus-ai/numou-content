package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicContent;
import tech.kayys.numou.content.spi.PublicContentRepository;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** PostgreSQL public reader pinned to the revision captured at publication time. */
public final class PostgresPublicContentRepository implements PublicContentRepository {
    private static final String FIND_PUBLISHED = """
        SELECT entry.content_id, entry.published_revision_number, revision.slug,
               revision.title, revision.body, entry.published_at
          FROM content_entry entry
          JOIN content_revision revision
            ON revision.tenant_id = entry.tenant_id
           AND revision.content_id = entry.content_id
           AND revision.revision_number = entry.published_revision_number
         WHERE entry.tenant_id = ?
           AND entry.public_slug = ?
           AND entry.status = 'PUBLISHED'
           AND entry.published_revision_number IS NOT NULL
           AND entry.published_at IS NOT NULL
        """;

    private final DataSource dataSource;

    public PostgresPublicContentRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public Optional<PublicContent> findPublishedBySlug(TenantId tenantId, String slug) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(slug, "slug");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_PUBLISHED)) {
            statement.setObject(1, tenantId.value());
            statement.setString(2, slug);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                Instant publishedAt = result.getTimestamp("published_at").toInstant();
                return Optional.of(new PublicContent(
                        result.getObject("content_id").toString(),
                        result.getInt("published_revision_number"),
                        result.getString("slug"),
                        result.getString("title"),
                        result.getString("body"),
                        publishedAt));
            }
        } catch (SQLException failure) {
            throw new IllegalStateException(
                    "Unable to read published content (SQLState=" + failure.getSQLState() + ")", failure);
        }
    }
}
