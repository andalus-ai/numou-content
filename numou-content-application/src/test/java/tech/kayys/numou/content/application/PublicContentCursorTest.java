package tech.kayys.numou.content.application;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class PublicContentCursorTest{
 @Test void roundTripsStableBoundary(){
  Instant at=Instant.parse("2026-12-23T01:02:03.123456Z");UUID id=UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
  var decoded=PublicContentCursor.decode(PublicContentCursor.encode(at,id));assertEquals(at,decoded.publishedAt());assertEquals(id,decoded.contentId());
 }
 @Test void rejectsMalformedAndUnsupportedCursors(){
  assertThrows(IllegalArgumentException.class,()->PublicContentCursor.decode("not-a-cursor"));
  String v2=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("v2|2026-01-01T00:00:00Z|01234567-89ab-cdef-0123-456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8));
  assertThrows(IllegalArgumentException.class,()->PublicContentCursor.decode(v2));
  assertThrows(IllegalArgumentException.class,()->PublicContentCursor.decode("x".repeat(257)));
 }
}
