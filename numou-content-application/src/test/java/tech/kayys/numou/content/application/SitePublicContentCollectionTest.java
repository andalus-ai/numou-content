package tech.kayys.numou.content.application;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SitePublicContentCollectionTest{
 @Test void resolvesSiteAndPassesExclusiveCursorWithBoundedPageSize(){
  var tenant=new TenantId(UUID.randomUUID());var site=UUID.randomUUID();var first=UUID.randomUUID();var second=UUID.randomUUID();
  Instant at=Instant.parse("2026-12-22T10:00:00Z");
  class Repo implements SitePublicContentRepository{
   Instant cursorAt;UUID cursorId;int limit;TenantId actualTenant;UUID actualSite;
   public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(TenantId t,UUID s,String l,List<String> c,String slug){return Optional.empty();}
   public List<SitePublicContent> listPublishedBySiteLocale(TenantId t,UUID s,String l,List<String> c,Instant a,UUID id,int n){
    actualTenant=t;actualSite=s;cursorAt=a;cursorId=id;limit=n;return List.of(item(s,first,at),item(s,second,at.minusSeconds(1)));
   }
   SitePublicContent item(UUID s,UUID id,Instant time){return new SitePublicContent(s,id.toString(),1,"en","en","slug","Title","Body",time);}
  }
  var repo=new Repo();var service=new SitePublicContentDeliveryService(
   new SiteDomainResolutionService(h->Optional.of(new ResolvedContentSite(tenant,site,"site","en"))),repo,new LocaleFallbackPolicy());
  var page=service.listByHostLocale("site.example","en",1,null).orElseThrow();
  assertEquals(tenant,repo.actualTenant);assertEquals(site,repo.actualSite);assertEquals(2,repo.limit);assertEquals(1,page.items().size());assertTrue(page.hasNext());
  service.listByHostLocale("site.example","en",1,page.nextCursor()).orElseThrow();
  assertEquals(at,repo.cursorAt);assertEquals(first,repo.cursorId);
 }
 @Test void rejectsInvalidBoundsAndCursor(){
  var service=new SitePublicContentDeliveryService(new SiteDomainResolutionService(h->Optional.empty()),
   new SitePublicContentRepository(){public Optional<SitePublicContent> findPublishedBySiteLocaleSlug(TenantId t,UUID s,String l,List<String> c,String slug){return Optional.empty();}},
   new LocaleFallbackPolicy());
  assertThrows(IllegalArgumentException.class,()->service.listByHostLocale("x","en",101,null));
  assertThrows(IllegalArgumentException.class,()->service.listByHostLocale("x","en",10,"invalid"));
 }
}
