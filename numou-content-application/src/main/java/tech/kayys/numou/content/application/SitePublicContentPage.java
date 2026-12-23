package tech.kayys.numou.content.application;
import tech.kayys.numou.content.spi.SitePublicContent;
import java.util.List;
import java.util.Objects;
/** One bounded page of public site content. nextCursor is absent on the final page. */
public record SitePublicContentPage(List<SitePublicContent> items, String nextCursor) {
 public SitePublicContentPage {
  items=List.copyOf(Objects.requireNonNull(items));
  if(items.stream().anyMatch(Objects::isNull)) throw new IllegalArgumentException("Page items must not contain null");
  if(nextCursor!=null && nextCursor.isBlank()) throw new IllegalArgumentException("nextCursor must not be blank");
 }
 public boolean hasNext(){return nextCursor!=null;}
}
