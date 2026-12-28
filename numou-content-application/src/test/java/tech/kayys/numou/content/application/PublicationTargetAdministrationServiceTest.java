package tech.kayys.numou.content.application;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.ContentId;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentPublicationTarget;
import tech.kayys.numou.content.spi.ContentPublicationTargetRepository;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PublicationTargetAdministrationServiceTest {
 static final class Fake implements ContentPublicationTargetRepository {
  final Map<String,ContentPublicationTarget> rows=new HashMap<>();
  boolean publishable=true;
  tech.kayys.numou.content.spi.PublicationActorContext lastActorContext;
  public boolean publish(TenantId t,ContentId c,UUID s,String l,int rev,String slug,tech.kayys.numou.content.spi.PublicationActorContext actor){lastActorContext=actor;return publish(t,c,s,l,rev,slug);}
  public boolean replace(TenantId t,ContentId c,UUID s,String l,int oldRev,int newRev,String slug,tech.kayys.numou.content.spi.PublicationActorContext actor){lastActorContext=actor;return replace(t,c,s,l,oldRev,newRev,slug);}
  public boolean unpublish(TenantId t,ContentId c,UUID s,String l,int rev,tech.kayys.numou.content.spi.PublicationActorContext actor){lastActorContext=actor;return unpublish(t,c,s,l,rev);}
  String key(TenantId t,ContentId c,UUID s,String l){return t.value()+":"+c.value()+":"+s+":"+l;}
  public boolean publish(TenantId t,ContentId c,UUID s,String l,int rev,String slug){
   if(!publishable||rows.containsKey(key(t,c,s,l)))return false;
   rows.put(key(t,c,s,l),new ContentPublicationTarget(t,c.toString(),s,l,rev,slug,Instant.EPOCH,Instant.EPOCH));return true;
  }
  public boolean replace(TenantId t,ContentId c,UUID s,String l,int oldRev,int newRev,String slug){
   String k=key(t,c,s,l);var old=rows.get(k);if(!publishable||old==null||old.publishedRevisionNumber()!=oldRev)return false;
   rows.put(k,new ContentPublicationTarget(t,c.toString(),s,l,newRev,slug,Instant.EPOCH,Instant.EPOCH));return true;
  }
  public boolean unpublish(TenantId t,ContentId c,UUID s,String l,int rev){
   String k=key(t,c,s,l);var old=rows.get(k);if(old==null||old.publishedRevisionNumber()!=rev)return false;rows.remove(k);return true;
  }
  public Optional<ContentPublicationTarget> find(TenantId t,ContentId c,UUID s,String l){return Optional.ofNullable(rows.get(key(t,c,s,l)));}
  public List<ContentPublicationTarget> listBySite(TenantId t,UUID s,int limit){return rows.values().stream().filter(x->x.tenantId().equals(t)&&x.siteId().equals(s)).limit(limit).toList();}
 }
 @Test void publishesNormalizedLocaleAndRoute(){
  var repo=new Fake();var service=new PublicationTargetAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var content=ContentId.newId();var site=UUID.randomUUID();
  service.publish(tenant,content,site,"id_ID",3,"berita-terbaru");
  var target=service.find(tenant,content,site,"id-id").orElseThrow();
  assertEquals(3,target.publishedRevisionNumber());assertEquals("berita-terbaru",target.publicSlug());
 }
 @Test void replacementAndUnpublishRequireExpectedRevision(){
  var repo=new Fake();var service=new PublicationTargetAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var content=ContentId.newId();var site=UUID.randomUUID();
  service.publish(tenant,content,site,"en",1,"first");
  assertThrows(IllegalStateException.class,()->service.replace(tenant,content,site,"en",9,2,"second"));
  service.replace(tenant,content,site,"en",1,2,"second");
  assertEquals(2,service.find(tenant,content,site,"en").orElseThrow().publishedRevisionNumber());
  assertThrows(IllegalStateException.class,()->service.unpublish(tenant,content,site,"en",1));
  service.unpublish(tenant,content,site,"en",2);
  assertTrue(service.find(tenant,content,site,"en").isEmpty());
 }
 @Test void rejectsDuplicateOrUnapprovedPublication(){
  var repo=new Fake();var service=new PublicationTargetAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var content=ContentId.newId();var site=UUID.randomUUID();
  repo.publishable=false;
  assertThrows(IllegalStateException.class,()->service.publish(tenant,content,site,"en",1,"news"));
  repo.publishable=true;service.publish(tenant,content,site,"en",1,"news");
  assertThrows(IllegalStateException.class,()->service.publish(tenant,content,site,"en",1,"news"));
 }
 @Test void validatesSlugLocaleAndListLimit(){
  var service=new PublicationTargetAdministrationService(new Fake(),new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var content=ContentId.newId();var site=UUID.randomUUID();
  assertThrows(IllegalArgumentException.class,()->service.publish(tenant,content,site,"bad_locale! ",1,"news"));
  assertThrows(IllegalArgumentException.class,()->service.publish(tenant,content,site,"en",1,"bad slug"));
  assertThrows(IllegalArgumentException.class,()->service.listBySite(tenant,site,101));
 }
 @Test void propagatesTrustedActorAndCorrelationContext(){
  var repo=new Fake();var service=new PublicationTargetAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var content=ContentId.newId();var site=UUID.randomUUID();
  var actor=new tech.kayys.numou.content.spi.PublicationActorContext("user:42","req-abc");
  service.publish(tenant,content,site,"en",1,"news",actor);
  assertEquals(actor,repo.lastActorContext);
  service.replace(tenant,content,site,"en",1,2,"news-v2",actor);
  assertEquals(actor,repo.lastActorContext);
  service.unpublish(tenant,content,site,"en",2,actor);
  assertEquals(actor,repo.lastActorContext);
 }
 @Test void publicationActorContextRejectsBlankOrOversizedValues(){
  assertThrows(IllegalArgumentException.class,()->new tech.kayys.numou.content.spi.PublicationActorContext(" ","corr"));
  assertThrows(IllegalArgumentException.class,()->new tech.kayys.numou.content.spi.PublicationActorContext("x".repeat(201),"corr"));
  assertThrows(IllegalArgumentException.class,()->new tech.kayys.numou.content.spi.PublicationActorContext("actor","x".repeat(129)));
 }

}
