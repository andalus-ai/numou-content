package tech.kayys.numou.content.postgres;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteLocale;
import tech.kayys.numou.content.spi.ContentSiteLocaleRepository;
/** PostgreSQL locale configuration adapter. Every operation includes tenant and site keys. */
public final class PostgresContentSiteLocaleRepository implements ContentSiteLocaleRepository {
 private final DataSource dataSource;
 public PostgresContentSiteLocaleRepository(DataSource dataSource){this.dataSource=Objects.requireNonNull(dataSource);}
 public boolean enable(TenantId t,UUID s,String l){
  String q="INSERT INTO content_site_locale (tenant_id,site_id,locale_tag,active,created_at,updated_at) SELECT tenant_id,site_id,?,TRUE,clock_timestamp(),clock_timestamp() FROM content_site WHERE tenant_id=? AND site_id=? AND active=TRUE ON CONFLICT (tenant_id,site_id,locale_tag) DO NOTHING";
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(q)){p.setString(1,l);p.setObject(2,t.value());p.setObject(3,s);return p.executeUpdate()==1;}catch(SQLException e){throw failure("enable site locale",e);}
 }
 public List<ContentSiteLocale> list(TenantId t,UUID s){
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(select()+" WHERE tenant_id=? AND site_id=? ORDER BY locale_tag")){p.setObject(1,t.value());p.setObject(2,s);try(ResultSet r=p.executeQuery()){List<ContentSiteLocale> out=new ArrayList<>();while(r.next())out.add(read(r));return List.copyOf(out);}}catch(SQLException e){throw failure("list site locales",e);}
 }
 public Optional<ContentSiteLocale> find(TenantId t,UUID s,String l){
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(select()+" WHERE tenant_id=? AND site_id=? AND locale_tag=?")){p.setObject(1,t.value());p.setObject(2,s);p.setString(3,l);try(ResultSet r=p.executeQuery()){return r.next()?Optional.of(read(r)):Optional.empty();}}catch(SQLException e){throw failure("find site locale",e);}
 }
 public boolean setDefault(TenantId t,UUID s,String l){
  String q="UPDATE content_site s SET default_locale=?,updated_at=GREATEST(s.updated_at,clock_timestamp()) WHERE s.tenant_id=? AND s.site_id=? AND s.active=TRUE AND EXISTS (SELECT 1 FROM content_site_locale l WHERE l.tenant_id=s.tenant_id AND l.site_id=s.site_id AND l.locale_tag=? AND l.active=TRUE)";
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(q)){p.setString(1,l);p.setObject(2,t.value());p.setObject(3,s);p.setString(4,l);return p.executeUpdate()==1;}catch(SQLException e){throw failure("set site default locale",e);}
 }
 public boolean retire(TenantId t,UUID s,String l){
  String q="UPDATE content_site_locale l SET active=FALSE,updated_at=GREATEST(l.updated_at,clock_timestamp()) WHERE l.tenant_id=? AND l.site_id=? AND l.locale_tag=? AND l.active=TRUE AND NOT EXISTS (SELECT 1 FROM content_site s WHERE s.tenant_id=l.tenant_id AND s.site_id=l.site_id AND s.default_locale=l.locale_tag) AND NOT EXISTS (SELECT 1 FROM content_publication_target p WHERE p.tenant_id=l.tenant_id AND p.site_id=l.site_id AND p.locale_tag=l.locale_tag)";
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(q)){p.setObject(1,t.value());p.setObject(2,s);p.setString(3,l);return p.executeUpdate()==1;}catch(SQLException e){throw failure("retire site locale",e);}
 }
 private String select(){return "SELECT tenant_id,site_id,locale_tag,active,created_at,updated_at FROM content_site_locale";}
 private ContentSiteLocale read(ResultSet r)throws SQLException{return new ContentSiteLocale(new TenantId(r.getObject("tenant_id",UUID.class)),r.getObject("site_id",UUID.class),r.getString("locale_tag"),r.getBoolean("active"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());}
 private IllegalStateException failure(String op,SQLException e){return new IllegalStateException("Unable to "+op+" (SQLState="+e.getSQLState()+")",e);}
}