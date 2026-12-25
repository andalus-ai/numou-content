package tech.kayys.numou.content.application;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteLocale;
import tech.kayys.numou.content.spi.ContentSiteLocaleRepository;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SiteLocaleAdministrationServiceTest {
 private static final Instant NOW=Instant.parse("2026-12-26T00:00:00Z");
 static final class Fake implements ContentSiteLocaleRepository {
  final Map<String,ContentSiteLocale> rows=new HashMap<>();
  String defaultLocale="en"; final Set<String> published=new HashSet<>();
  String key(TenantId t,UUID s,String l){return t.value()+":"+s+":"+l;}
  public boolean enable(TenantId t,UUID s,String l){String k=key(t,s,l);if(rows.containsKey(k))return false;rows.put(k,new ContentSiteLocale(t,s,l,true,NOW,NOW));return true;}
  public List<ContentSiteLocale> list(TenantId t,UUID s){return rows.values().stream().filter(x->x.tenantId().equals(t)&&x.siteId().equals(s)).sorted(Comparator.comparing(ContentSiteLocale::localeTag)).toList();}
  public Optional<ContentSiteLocale> find(TenantId t,UUID s,String l){return Optional.ofNullable(rows.get(key(t,s,l)));}
  public boolean setDefault(TenantId t,UUID s,String l){var row=find(t,s,l).orElse(null);if(row==null||!row.active())return false;defaultLocale=l;return true;}
  public boolean retire(TenantId t,UUID s,String l){var row=find(t,s,l).orElse(null);if(row==null||!row.active()||l.equals(defaultLocale)||published.contains(l))return false;rows.put(key(t,s,l),new ContentSiteLocale(t,s,l,false,row.createdAt(),NOW));return true;}
 }
 @Test void normalizesAndListsLocalesWithinSiteAndTenant(){
  var repo=new Fake();var service=new SiteLocaleAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var site=UUID.randomUUID();
  assertEquals("id-id",service.enable(tenant,site,"id_ID").localeTag());
  assertEquals(1,service.list(tenant,site).size());
  assertTrue(service.list(new TenantId(UUID.randomUUID()),site).isEmpty());
  assertThrows(IllegalStateException.class,()->service.enable(tenant,site,"ID-id"));
 }
 @Test void defaultMustBeEnabledAndCannotBeRetired(){
  var repo=new Fake();var service=new SiteLocaleAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var site=UUID.randomUUID();
  assertThrows(IllegalStateException.class,()->service.setDefault(tenant,site,"id"));
  service.enable(tenant,site,"id");service.setDefault(tenant,site,"id");
  assertThrows(IllegalStateException.class,()->service.retire(tenant,site,"id"));
 }
 @Test void publishedLocaleCannotBeRetiredAndUnusedLocaleCan(){
  var repo=new Fake();var service=new SiteLocaleAdministrationService(repo,new LocaleFallbackPolicy());
  var tenant=new TenantId(UUID.randomUUID());var site=UUID.randomUUID();
  service.enable(tenant,site,"fr");repo.published.add("fr");
  assertThrows(IllegalStateException.class,()->service.retire(tenant,site,"fr"));
  repo.published.clear();service.retire(tenant,site,"fr");
  assertFalse(service.find(tenant,site,"fr").orElseThrow().active());
  assertThrows(IllegalStateException.class,()->service.enable(tenant,site,"fr"));
 }
 @Test void rejectsMalformedLocale(){
  var service=new SiteLocaleAdministrationService(new Fake(),new LocaleFallbackPolicy());
  assertThrows(IllegalArgumentException.class,()->service.enable(new TenantId(UUID.randomUUID()),UUID.randomUUID(),"bad_locale!"));
 }
}
