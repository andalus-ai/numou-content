package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteDomainRepository;
import tech.kayys.numou.content.spi.ResolvedContentSite;
import javax.sql.DataSource;
import java.sql.*;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class PostgresContentSiteDomainRepository implements ContentSiteDomainRepository {
    private static final String SQL = """
        SELECT site.tenant_id, site.site_id, site.site_key, site.default_locale
          FROM content_site_domain domain
          JOIN content_site site
            ON site.tenant_id = domain.tenant_id AND site.site_id = domain.site_id
         WHERE domain.hostname = ? AND domain.verified_at IS NOT NULL
           AND domain.active = TRUE AND site.active = TRUE
        """;
    private final DataSource dataSource;
    public PostgresContentSiteDomainRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }
    @Override public Optional<ResolvedContentSite> findActiveSiteByVerifiedHostname(String hostname) {
        Objects.requireNonNull(hostname);
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(SQL)) {
            p.setString(1,hostname);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next()) return Optional.empty();
                return Optional.of(new ResolvedContentSite(
                    new TenantId(r.getObject("tenant_id", UUID.class)),
                    r.getObject("site_id",UUID.class),r.getString("site_key"),r.getString("default_locale")));
            }
        } catch(SQLException e) {
            throw new IllegalStateException("Unable to resolve verified content site (SQLState="+e.getSQLState()+")",e);
        }
    }
}
