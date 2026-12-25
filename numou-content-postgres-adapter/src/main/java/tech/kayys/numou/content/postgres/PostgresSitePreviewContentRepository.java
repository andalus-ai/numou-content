package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.SitePreviewContent;
import tech.kayys.numou.content.spi.SitePreviewContentRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/** PostgreSQL implementation that reads only the token-authorized immutable revision. */
public final class PostgresSitePreviewContentRepository implements SitePreviewContentRepository {
    private static final String SQL = """
        SELECT s.site_id, r.content_id, r.revision_number,
               translated.locale_tag AS resolved_locale,
               COALESCE(translated.title, r.title) AS title,
               COALESCE(translated.body, r.body) AS body
          FROM content_site s
          JOIN content_revision r
            ON r.tenant_id = s.tenant_id
           AND r.content_id = ?
           AND r.revision_number = ?
          LEFT JOIN LATERAL (
              SELECT tr.locale_tag, tr.title, tr.body
                FROM unnest(?::varchar[]) WITH ORDINALITY AS candidate(locale_tag, priority)
                JOIN content_revision_translation tr
                  ON tr.tenant_id = r.tenant_id
                 AND tr.content_id = r.content_id
                 AND tr.revision_number = r.revision_number
                 AND tr.locale_tag = candidate.locale_tag
               ORDER BY candidate.priority
               LIMIT 1
          ) translated ON TRUE
         WHERE s.tenant_id = ?
           AND s.site_id = ?
           AND s.active = TRUE
        """;

    private final DataSource dataSource;

    public PostgresSitePreviewContentRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public Optional<SitePreviewContent> findRevision(TenantId tenantId, UUID siteId,
            String requestedLocale, List<String> localeCandidates,
            String contentId, int revisionNumber) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(siteId);
        Objects.requireNonNull(requestedLocale);
        Objects.requireNonNull(localeCandidates);
        Objects.requireNonNull(contentId);
        if (localeCandidates.isEmpty() || localeCandidates.size() > 20)
            throw new IllegalArgumentException("localeCandidates must contain 1..20 entries");
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL)) {
            statement.setObject(1, UUID.fromString(contentId));
            statement.setInt(2, revisionNumber);
            statement.setArray(3, connection.createArrayOf("varchar", localeCandidates.toArray()));
            statement.setObject(4, tenantId.value());
            statement.setObject(5, siteId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                return Optional.of(new SitePreviewContent(
                        result.getObject("site_id", UUID.class),
                        result.getObject("content_id", UUID.class).toString(),
                        result.getInt("revision_number"),
                        requestedLocale,
                        result.getString("resolved_locale"),
                        result.getString("title"),
                        result.getString("body")));
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IllegalStateException("Unable to resolve site preview revision", failure);
        }
    }
}
