package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSite;
import tech.kayys.numou.content.spi.ContentSiteRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL site administration adapter; every operation is tenant-scoped. */
public final class PostgresContentSiteRepository implements ContentSiteRepository {
    private final DataSource dataSource;
    public PostgresContentSiteRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override public boolean create(ContentSite site) {
        String sql = """
            INSERT INTO content_site
                (tenant_id, site_id, site_key, display_name, default_locale, active, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, TRUE, ?, ?)
            ON CONFLICT DO NOTHING
            """;
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setObject(1,site.tenantId().value()); p.setObject(2,site.siteId());
            p.setString(3,site.siteKey()); p.setString(4,site.displayName()); p.setString(5,site.defaultLocale());
            p.setTimestamp(6,Timestamp.from(site.createdAt())); p.setTimestamp(7,Timestamp.from(site.updatedAt()));
            return p.executeUpdate()==1;
        } catch(SQLException e) { throw failure("create content site",e); }
    }

    @Override public Optional<ContentSite> find(TenantId tenantId, UUID siteId) {
        String sql = selectColumns() + " WHERE tenant_id = ? AND site_id = ?";
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setObject(1,tenantId.value()); p.setObject(2,siteId);
            try(ResultSet r=p.executeQuery()) { return r.next()?Optional.of(read(r)):Optional.empty(); }
        } catch(SQLException e) { throw failure("read content site",e); }
    }

    @Override public List<ContentSite> list(TenantId tenantId, int limit) {
        if(limit<1 || limit>100) throw new IllegalArgumentException("limit must be between 1 and 100");
        String sql = selectColumns() + " WHERE tenant_id = ? ORDER BY site_key ASC LIMIT ?";
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setObject(1,tenantId.value()); p.setInt(2,limit);
            try(ResultSet r=p.executeQuery()) {
                List<ContentSite> sites=new ArrayList<>();
                while(r.next()) sites.add(read(r));
                return List.copyOf(sites);
            }
        } catch(SQLException e) { throw failure("list content sites",e); }
    }

    @Override public boolean updateConfiguration(TenantId tenantId, UUID siteId,
            String displayName, String defaultLocale) {
        String sql = """
            UPDATE content_site SET display_name=?, default_locale=?, updated_at=GREATEST(updated_at, clock_timestamp())
             WHERE tenant_id=? AND site_id=? AND active=TRUE
            """;
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setString(1,displayName); p.setString(2,defaultLocale);
            p.setObject(3,tenantId.value()); p.setObject(4,siteId);
            return p.executeUpdate()==1;
        } catch(SQLException e) { throw failure("update content site configuration",e); }
    }

    @Override public boolean deactivate(TenantId tenantId, UUID siteId) {
        String sql = """
            UPDATE content_site SET active=FALSE, updated_at=GREATEST(updated_at, clock_timestamp())
             WHERE tenant_id=? AND site_id=? AND active=TRUE
            """;
        try (Connection c=dataSource.getConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setObject(1,tenantId.value()); p.setObject(2,siteId);
            return p.executeUpdate()==1;
        } catch(SQLException e) { throw failure("deactivate content site",e); }
    }

    private String selectColumns() {
        return "SELECT tenant_id,site_id,site_key,display_name,default_locale,active,created_at,updated_at FROM content_site";
    }
    private ContentSite read(ResultSet r) throws SQLException {
        return new ContentSite(new TenantId(r.getObject("tenant_id",UUID.class)),
                r.getObject("site_id",UUID.class),r.getString("site_key"),r.getString("display_name"),
                r.getString("default_locale"),r.getBoolean("active"),
                r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());
    }
    private IllegalStateException failure(String operation, SQLException e) {
        return new IllegalStateException("Unable to "+operation+" (SQLState="+e.getSQLState()+")",e);
    }
}
