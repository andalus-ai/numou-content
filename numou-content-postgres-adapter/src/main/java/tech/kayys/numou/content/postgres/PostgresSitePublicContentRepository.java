package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.SitePublicContent;
import tech.kayys.numou.content.spi.SitePublicContentRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class PostgresSitePublicContentRepository implements SitePublicContentRepository {
    private static final String SQL = """
        SELECT target.site_id, target.content_id, target.published_revision_number,
               target.locale_tag AS requested_locale,
               COALESCE(translation.locale_tag, site.default_locale) AS resolved_locale,
               target.public_slug,
               COALESCE(translation.title, revision.title) AS title,
               COALESCE(translation.body, revision.body) AS body,
               target.published_at
          FROM content_publication_target target
          JOIN content_site site
            ON site.tenant_id = target.tenant_id AND site.site_id = target.site_id
          JOIN content_revision revision
            ON revision.tenant_id = target.tenant_id
           AND revision.content_id = target.content_id
           AND revision.revision_number = target.published_revision_number
          LEFT JOIN LATERAL (
              SELECT localized.locale_tag, localized.title, localized.body
                FROM unnest(?::varchar[]) WITH ORDINALITY candidate(locale_tag, priority)
                JOIN content_revision_translation localized
                  ON localized.tenant_id = target.tenant_id
                 AND localized.content_id = target.content_id
                 AND localized.revision_number = target.published_revision_number
                 AND localized.locale_tag = candidate.locale_tag
               ORDER BY candidate.priority
               LIMIT 1
          ) translation ON TRUE
         WHERE target.tenant_id = ? AND target.site_id = ?
           AND target.locale_tag = ? AND target.public_slug = ?
           AND site.active = TRUE
        """;
    private final DataSource dataSource;
    public PostgresSitePublicContentRepository(DataSource dataSource) {
        this.dataSource=Objects.requireNonNull(dataSource);
    }
    @Override public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(
            TenantId tenantId, UUID siteId, String requestedLocale,
            List<String> localeCandidates, String slug) {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(siteId);
        Objects.requireNonNull(requestedLocale); Objects.requireNonNull(localeCandidates);
        Objects.requireNonNull(slug);
        if(localeCandidates.isEmpty() || localeCandidates.size()>20)
            throw new IllegalArgumentException("One to twenty locale candidates are required");
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(SQL)) {
            Array candidates=c.createArrayOf("varchar",localeCandidates.toArray());
            try {
                p.setArray(1,candidates); p.setObject(2,tenantId.value()); p.setObject(3,siteId);
                p.setString(4,requestedLocale); p.setString(5,slug);
                try(ResultSet r=p.executeQuery()) {
                    if(!r.next()) return Optional.empty();
                    return Optional.of(new SitePublicContent(
                        r.getObject("site_id",UUID.class),r.getObject("content_id",UUID.class).toString(),
                        r.getInt("published_revision_number"),r.getString("requested_locale"),
                        r.getString("resolved_locale"),r.getString("public_slug"),r.getString("title"),
                        r.getString("body"),r.getTimestamp("published_at").toInstant()));
                }
            } finally { candidates.free(); }
        } catch(SQLException e) {
            throw new IllegalStateException("Unable to read site publication (SQLState="+e.getSQLState()+")",e);
        }
    }
}
