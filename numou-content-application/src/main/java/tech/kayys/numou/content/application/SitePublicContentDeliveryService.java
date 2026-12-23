package tech.kayys.numou.content.application;
import tech.kayys.numou.content.spi.ResolvedContentSite;
import tech.kayys.numou.content.spi.SitePublicContent;
import tech.kayys.numou.content.spi.SitePublicContentRepository;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
/** Public delivery resolves the tenant/site from a verified host before querying content. */
public final class SitePublicContentDeliveryService {
 private static final int MAX_PAGE_SIZE=100;
 private final SiteDomainResolutionService sites;
 private final SitePublicContentRepository content;
 private final LocaleFallbackPolicy locales;
 public SitePublicContentDeliveryService(SiteDomainResolutionService sites,SitePublicContentRepository content,LocaleFallbackPolicy locales){
  this.sites=Objects.requireNonNull(sites);this.content=Objects.requireNonNull(content);this.locales=Objects.requireNonNull(locales);
 }
 public Optional<PublishedSiteResponse> findByHostLocaleSlug(String host,String requestedLocale,String slug){
  if(slug==null||slug.isBlank()||slug.length()>500)throw new IllegalArgumentException("slug must contain 1..500 characters");
  String normalizedRequested=locales.normalize(requestedLocale);
  Optional<ResolvedContentSite> resolved=sites.resolve(host);
  if(resolved.isEmpty())return Optional.empty();
  ResolvedContentSite site=resolved.get();
  var candidates=locales.candidates(normalizedRequested,site.defaultLocale());
  return content.findPublishedBySiteLocaleSlug(site.tenantId(),site.siteId(),normalizedRequested,candidates,slug)
    .map(snapshot->new PublishedSiteResponse(snapshot,etag(snapshot)));
 }
 /** Lists exact-locale publication routes with translation fallback and keyset pagination. */
 public Optional<SitePublicContentPage> listByHostLocale(String host,String requestedLocale,int pageSize,String cursor){
  if(pageSize<1||pageSize>MAX_PAGE_SIZE)throw new IllegalArgumentException("pageSize must be between 1 and "+MAX_PAGE_SIZE);
  String normalizedRequested=locales.normalize(requestedLocale);
  PublicContentCursor.Boundary boundary=PublicContentCursor.decode(cursor);
  Optional<ResolvedContentSite> resolved=sites.resolve(host);
  if(resolved.isEmpty())return Optional.empty();
  ResolvedContentSite site=resolved.get();
  List<String> candidates=locales.candidates(normalizedRequested,site.defaultLocale());
  List<SitePublicContent> fetched=content.listPublishedBySiteLocale(site.tenantId(),site.siteId(),normalizedRequested,candidates,
    boundary==null?null:boundary.publishedAt(),boundary==null?null:boundary.contentId(),pageSize+1);
  boolean hasMore=fetched.size()>pageSize;
  List<SitePublicContent> visible=List.copyOf(fetched.subList(0,Math.min(pageSize,fetched.size())));
  String next=null;
  if(hasMore){
   SitePublicContent last=visible.get(visible.size()-1);
   next=PublicContentCursor.encode(last.publishedAt(),UUID.fromString(last.contentId()));
  }
  return Optional.of(new SitePublicContentPage(visible,next));
 }
 private String etag(SitePublicContent content){
  try{
   MessageDigest digest=MessageDigest.getInstance("SHA-256");
   update(digest,content.siteId().toString());update(digest,content.contentId());update(digest,Integer.toString(content.revisionNumber()));
   update(digest,content.requestedLocale());update(digest,content.resolvedLocale());update(digest,content.slug());
   update(digest,content.title());update(digest,content.body());update(digest,content.publishedAt().toString());
   return "\""+HexFormat.of().formatHex(digest.digest())+"\"";
  }catch(NoSuchAlgorithmException impossible){throw new IllegalStateException("SHA-256 is required by the Java runtime",impossible);}
 }
 private void update(MessageDigest digest,String value){
  byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
  digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());digest.update(bytes);
 }
 public record PublishedSiteResponse(SitePublicContent content,String etag){
  public PublishedSiteResponse{Objects.requireNonNull(content);Objects.requireNonNull(etag);}
 }
}
