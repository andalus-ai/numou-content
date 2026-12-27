package tech.kayys.numou.content.postgres;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentPublicationTarget;
import tech.kayys.numou.content.spi.ContentPublicationTargetRepository;
import tech.kayys.numou.content.spi.PublicationActorContext;
/** PostgreSQL adapter. Publish/replace/unpublish, audit history and cache-outbox effects are atomic. */
public final class PostgresContentPublicationTargetRepository implements ContentPublicationTargetRepository {
 private final DataSource dataSource;
 public PostgresContentPublicationTargetRepository(DataSource dataSource){this.dataSource=Objects.requireNonNull(dataSource);}
 @Override public boolean publish(TenantId t,ContentId c,UUID s,String l,int revision,String slug){
  return publish(t,c,s,l,revision,slug,null);
 }
 @Override public boolean publish(TenantId t,ContentId c,UUID s,String l,int revision,String slug,PublicationActorContext actor){
  return transact(connection->{
   setAuditContext(connection,actor);
   if(!lockPublishable(connection,t,c,s,l,revision))return false;
   String sql="INSERT INTO content_publication_target(tenant_id,content_id,site_id,locale_tag,published_revision_number,public_slug,published_at,updated_at) VALUES(?,?,?,?,?,?,clock_timestamp(),clock_timestamp()) ON CONFLICT(tenant_id,content_id,site_id,locale_tag) DO NOTHING";
   try(PreparedStatement p=connection.prepareStatement(sql)){p.setObject(1,t.value());p.setObject(2,c.value());p.setObject(3,s);p.setString(4,l);p.setInt(5,revision);p.setString(6,slug);return p.executeUpdate()==1;}
  });
 }
 @Override public boolean replace(TenantId t,ContentId c,UUID s,String l,int oldRevision,int newRevision,String slug){
  return replace(t,c,s,l,oldRevision,newRevision,slug,null);
 }
 @Override public boolean replace(TenantId t,ContentId c,UUID s,String l,int oldRevision,int newRevision,String slug,PublicationActorContext actor){
  return transact(connection->{
   setAuditContext(connection,actor);
   if(!lockPublishable(connection,t,c,s,l,newRevision))return false;
   String delete="DELETE FROM content_publication_target WHERE tenant_id=? AND content_id=? AND site_id=? AND locale_tag=? AND published_revision_number=?";
   try(PreparedStatement p=connection.prepareStatement(delete)){p.setObject(1,t.value());p.setObject(2,c.value());p.setObject(3,s);p.setString(4,l);p.setInt(5,oldRevision);if(p.executeUpdate()!=1)return false;}
   String insert="INSERT INTO content_publication_target(tenant_id,content_id,site_id,locale_tag,published_revision_number,public_slug,published_at,updated_at) VALUES(?,?,?,?,?,?,clock_timestamp(),clock_timestamp())";
   try(PreparedStatement p=connection.prepareStatement(insert)){p.setObject(1,t.value());p.setObject(2,c.value());p.setObject(3,s);p.setString(4,l);p.setInt(5,newRevision);p.setString(6,slug);return p.executeUpdate()==1;}
  });
 }
 @Override public boolean unpublish(TenantId t,ContentId c,UUID s,String l,int expectedRevision){
  return unpublish(t,c,s,l,expectedRevision,null);
 }
 @Override public boolean unpublish(TenantId t,ContentId c,UUID s,String l,int expectedRevision,PublicationActorContext actor){
  return transact(connection->{
   setAuditContext(connection,actor);
   String sql="DELETE FROM content_publication_target WHERE tenant_id=? AND content_id=? AND site_id=? AND locale_tag=? AND published_revision_number=?";
   try(PreparedStatement p=connection.prepareStatement(sql)){p.setObject(1,t.value());p.setObject(2,c.value());p.setObject(3,s);p.setString(4,l);p.setInt(5,expectedRevision);return p.executeUpdate()==1;}
  });
 }
 /** Always overwrite both transaction-local settings, including empty values, to prevent pooled-session leakage. */
 private void setAuditContext(Connection connection,PublicationActorContext actor)throws SQLException{
  String sql="SELECT set_config('app.actor_id', ?, true), set_config('app.correlation_id', ?, true)";
  try(PreparedStatement p=connection.prepareStatement(sql)){
   p.setString(1,actor==null||actor.actorId()==null?"":actor.actorId());
   p.setString(2,actor==null||actor.correlationId()==null?"":actor.correlationId());
   p.execute();
  }
 }
 @Override public Optional<ContentPublicationTarget> find(TenantId t,ContentId c,UUID s,String l){
  String sql=select()+" WHERE tenant_id=? AND content_id=? AND site_id=? AND locale_tag=?";
  try(Connection connection=dataSource.getConnection();PreparedStatement p=connection.prepareStatement(sql)){
   p.setObject(1,t.value());p.setObject(2,c.value());p.setObject(3,s);p.setString(4,l);
   try(ResultSet r=p.executeQuery()){return r.next()?Optional.of(map(r)):Optional.empty();}
  }catch(SQLException e){throw failure("find publication target",e);}
 }
 @Override public List<ContentPublicationTarget> listBySite(TenantId t,UUID s,int limit){
  if(limit<1||limit>100)throw new IllegalArgumentException("limit must be between 1 and 100");
  String sql=select()+" WHERE tenant_id=? AND site_id=? ORDER BY locale_tag,public_slug,content_id LIMIT ?";
  try(Connection connection=dataSource.getConnection();PreparedStatement p=connection.prepareStatement(sql)){
   p.setObject(1,t.value());p.setObject(2,s);p.setInt(3,limit);
   try(ResultSet r=p.executeQuery()){List<ContentPublicationTarget> rows=new ArrayList<>();while(r.next())rows.add(map(r));return List.copyOf(rows);}
  }catch(SQLException e){throw failure("list publication targets",e);}
 }
 private boolean lockPublishable(Connection c,TenantId t,ContentId id,UUID site,String locale,int revision)throws SQLException{
  String entry="SELECT 1 FROM content_entry WHERE tenant_id=? AND content_id=? AND current_revision=? AND status IN ('APPROVED','PUBLISHED') FOR UPDATE";
  try(PreparedStatement p=c.prepareStatement(entry)){p.setObject(1,t.value());p.setObject(2,id.value());p.setInt(3,revision);try(ResultSet r=p.executeQuery()){if(!r.next())return false;}}
  String siteSql="SELECT 1 FROM content_site WHERE tenant_id=? AND site_id=? AND active=TRUE FOR UPDATE";
  try(PreparedStatement p=c.prepareStatement(siteSql)){p.setObject(1,t.value());p.setObject(2,site);try(ResultSet r=p.executeQuery()){if(!r.next())return false;}}
  String localeSql="SELECT 1 FROM content_site_locale WHERE tenant_id=? AND site_id=? AND locale_tag=? AND active=TRUE";
  try(PreparedStatement p=c.prepareStatement(localeSql)){p.setObject(1,t.value());p.setObject(2,site);p.setString(3,locale);try(ResultSet r=p.executeQuery()){return r.next();}}
 }
 private String select(){return "SELECT tenant_id,content_id,site_id,locale_tag,published_revision_number,public_slug,published_at,updated_at FROM content_publication_target";}
 private ContentPublicationTarget map(ResultSet r)throws SQLException{return new ContentPublicationTarget(
  new TenantId(r.getObject("tenant_id",UUID.class)),r.getObject("content_id",UUID.class).toString(),
  r.getObject("site_id",UUID.class),r.getString("locale_tag"),r.getInt("published_revision_number"),
  r.getString("public_slug"),r.getTimestamp("published_at").toInstant(),r.getTimestamp("updated_at").toInstant());}
 private <T>T transact(SqlWork<T> work){
  try(Connection c=dataSource.getConnection()){c.setAutoCommit(false);try{T value=work.run(c);c.commit();return value;}
   catch(Exception e){c.rollback();if(e instanceof SQLException sql)throw failure("administer publication target",sql);throw (RuntimeException)e;}}
  catch(SQLException e){throw failure("administer publication target",e);}
 }
 @FunctionalInterface private interface SqlWork<T>{T run(Connection c)throws Exception;}
 private IllegalStateException failure(String op,SQLException e){return new IllegalStateException("Unable to "+op+" (SQLState="+e.getSQLState()+")",e);}
}
