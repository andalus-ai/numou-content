package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PreviewGrant;
import tech.kayys.numou.content.spi.PreviewTokenRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.*;

public final class PostgresPreviewTokenRepository implements PreviewTokenRepository {
    private final DataSource dataSource;
    public PostgresPreviewTokenRepository(DataSource dataSource){this.dataSource=Objects.requireNonNull(dataSource);}

    @Override public void create(TenantId tenant,UUID id,String digest,String contentId,int revision,Instant expires,Instant created){
        insert(tenant,null,null,id,digest,contentId,revision,expires,created);
    }

    @Override public void createScoped(TenantId tenant,UUID siteId,String localeTag,UUID id,
            String digest,String contentId,int revision,Instant expires,Instant created){
        Objects.requireNonNull(siteId);Objects.requireNonNull(localeTag);
        insert(tenant,siteId,localeTag,id,digest,contentId,revision,expires,created);
    }

    private void insert(TenantId tenant,UUID siteId,String localeTag,UUID id,String digest,
            String contentId,int revision,Instant expires,Instant created){
        String sql="INSERT INTO content_preview_token(tenant_id,token_id,token_digest,content_id,revision_number,expires_at,created_at,site_id,locale_tag) VALUES (?,?,?,?,?,?,?,?,?)";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setObject(1,tenant.value());p.setObject(2,id);p.setString(3,digest);
            p.setObject(4,UUID.fromString(contentId));p.setInt(5,revision);
            p.setTimestamp(6,Timestamp.from(expires));p.setTimestamp(7,Timestamp.from(created));
            p.setObject(8,siteId);p.setString(9,localeTag);p.executeUpdate();
        }catch(SQLException e){throw failure("create preview token",e);}
    }

    @Override public Optional<PreviewGrant> findActive(TenantId tenant,String digest,Instant now){
        String sql="SELECT token_id,content_id,revision_number,expires_at,site_id,locale_tag FROM content_preview_token WHERE tenant_id=? AND token_digest=? AND revoked_at IS NULL AND expires_at>?";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setObject(1,tenant.value());p.setString(2,digest);p.setTimestamp(3,Timestamp.from(now));
            try(ResultSet r=p.executeQuery()){
                if(!r.next())return Optional.empty();
                return Optional.of(new PreviewGrant(r.getObject("token_id",UUID.class),
                    r.getObject("content_id",UUID.class).toString(),r.getInt("revision_number"),
                    r.getTimestamp("expires_at").toInstant(),r.getObject("site_id",UUID.class),
                    r.getString("locale_tag")));
            }
        }catch(SQLException e){throw failure("resolve preview token",e);}
    }

    @Override public boolean revoke(TenantId tenant,UUID id,Instant revoked){
        String sql="UPDATE content_preview_token SET revoked_at=? WHERE tenant_id=? AND token_id=? AND revoked_at IS NULL AND expires_at>?";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setTimestamp(1,Timestamp.from(revoked));p.setObject(2,tenant.value());p.setObject(3,id);p.setTimestamp(4,Timestamp.from(revoked));
            return p.executeUpdate()==1;
        }catch(SQLException e){throw failure("revoke preview token",e);}
    }
    private IllegalStateException failure(String op,SQLException e){
        return new IllegalStateException("Unable to "+op+" (SQLState="+e.getSQLState()+")",e);
    }
}
