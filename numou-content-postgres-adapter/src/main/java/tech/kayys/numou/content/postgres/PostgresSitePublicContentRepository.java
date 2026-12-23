package tech.kayys.numou.content.postgres;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.SitePublicContent;
import tech.kayys.numou.content.spi.SitePublicContentRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
public final class PostgresSitePublicContentRepository implements SitePublicContentRepository {
 private static final String SQL="""
  SELECT target.site_id,target.content_id,target.published_revision_number,target.locale_tag AS requested_locale,
   COALESCE(translation.locale_tag,site.default_locale) AS resolved_locale,target.public_slug,
   COALESCE(translation.title,revision.title) AS title,COALESCE(translation.body,revision.body) AS body,target.published_at
  FROM content_publication_target target
  JOIN content_site site ON site.tenant_id=target.tenant_id AND site.site_id=target.site_id
  JOIN content_revision revision ON revision.tenant_id=target.tenant_id AND revision.content_id=target.content_id
   AND revision.revision_number=target.published_revision_number
  LEFT JOIN LATERAL (
   SELECT localized.locale_tag,localized.title,localized.body FROM unnest(?::varchar[]) WITH ORDINALITY candidate(locale_tag,priority)
   JOIN content_revision_translation localized ON localized.tenant_id=target.tenant_id AND localized.content_id=target.content_id
    AND localized.revision_number=target.published_revision_number AND localized.locale_tag=candidate.locale_tag
   ORDER BY candidate.priority LIMIT 1
  ) translation ON TRUE
  WHERE target.tenant_id=? AND target.site_id=? AND target.locale_tag=? AND target.public_slug=? AND site.active=TRUE
  """;
 private static final String LIST_SQL="""
  SELECT target.site_id,target.content_id,target.published_revision_number,target.locale_tag AS requested_locale,
   COALESCE(translation.locale_tag,site.default_locale) AS resolved_locale,target.public_slug,
   COALESCE(translation.title,revision.title) AS title,COALESCE(translation.body,revision.body) AS body,target.published_at
  FROM content_publication_target target
  JOIN content_site site ON site.tenant_id=target.tenant_id AND site.site_id=target.site_id
  JOIN content_revision revision ON revision.tenant_id=target.tenant_id AND revision.content_id=target.content_id
   AND revision.revision_number=target.published_revision_number
  LEFT JOIN LATERAL (
   SELECT localized.locale_tag,localized.title,localized.body FROM unnest(?::varchar[]) WITH ORDINALITY candidate(locale_tag,priority)
   JOIN content_revision_translation localized ON localized.tenant_id=target.tenant_id AND localized.content_id=target.content_id
    AND localized.revision_number=target.published_revision_number AND localized.locale_tag=candidate.locale_tag
   ORDER BY candidate.priority LIMIT 1
  ) translation ON TRUE
  WHERE target.tenant_id=? AND target.site_id=? AND target.locale_tag=? AND site.active=TRUE
   AND (? IS NULL OR (target.published_at,target.content_id)<(?,?))
  ORDER BY target.published_at DESC,target.content_id DESC LIMIT ?
  """;
 private final DataSource dataSource;
 public PostgresSitePublicContentRepository(DataSource dataSource){this.dataSource=Objects.requireNonNull(dataSource);}
 @Override public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(TenantId tenantId,UUID siteId,String requestedLocale,List<String> candidates,String slug){
  Objects.requireNonNull(tenantId);Objects.requireNonNull(siteId);Objects.requireNonNull(requestedLocale);Objects.requireNonNull(slug);validateCandidates(candidates);
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(SQL)){
   Array a=c.createArrayOf("varchar",candidates.toArray());
   try{p.setArray(1,a);p.setObject(2,tenantId.value());p.setObject(3,siteId);p.setString(4,requestedLocale);p.setString(5,slug);
    try(ResultSet r=p.executeQuery()){return r.next()?Optional.of(map(r)):Optional.empty();}
   }finally{a.free();}
  }catch(SQLException e){throw failure("read site publication",e);}
 }
 @Override public List<SitePublicContent> listPublishedBySiteLocale(TenantId tenantId,UUID siteId,String requestedLocale,
   List<String> candidates,Instant beforeAt,UUID beforeId,int limit){
  Objects.requireNonNull(tenantId);Objects.requireNonNull(siteId);Objects.requireNonNull(requestedLocale);
  if((beforeAt==null)!=(beforeId==null))throw new IllegalArgumentException("cursor timestamp and content id must be supplied together");
  if(limit<1||limit>101)throw new IllegalArgumentException("limit must be between 1 and 101");
  validateCandidates(candidates);
  try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(LIST_SQL)){
   Array a=c.createArrayOf("varchar",candidates.toArray());
   try{
    p.setArray(1,a);p.setObject(2,tenantId.value());p.setObject(3,siteId);p.setString(4,requestedLocale);
    if(beforeAt==null){p.setNull(5,Types.TIMESTAMP_WITH_TIMEZONE);p.setNull(6,Types.TIMESTAMP_WITH_TIMEZONE);p.setNull(7,Types.OTHER);}
    else{p.setTimestamp(5,Timestamp.from(beforeAt));p.setTimestamp(6,Timestamp.from(beforeAt));p.setObject(7,beforeId);}
    p.setInt(8,limit);
    List<SitePublicContent> rows=new ArrayList<>();
    try(ResultSet r=p.executeQuery()){while(r.next())rows.add(map(r));}
    return List.copyOf(rows);
   }finally{a.free();}
  }catch(SQLException e){throw failure("list site publications",e);}
 }
 private SitePublicContent map(ResultSet r)throws SQLException{
  return new SitePublicContent(r.getObject("site_id",UUID.class),r.getObject("content_id",UUID.class).toString(),
   r.getInt("published_revision_number"),r.getString("requested_locale"),r.getString("resolved_locale"),
   r.getString("public_slug"),r.getString("title"),r.getString("body"),r.getTimestamp("published_at").toInstant());
 }
 private void validateCandidates(List<String> candidates){
  Objects.requireNonNull(candidates);if(candidates.isEmpty()||candidates.size()>20)throw new IllegalArgumentException("One to twenty locale candidates are required");
 }
 private IllegalStateException failure(String op,SQLException e){return new IllegalStateException("Unable to "+op+" (SQLState="+e.getSQLState()+")",e);}
}
