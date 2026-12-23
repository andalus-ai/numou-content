package tech.kayys.numou.content.application;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
/** Versioned opaque pagination boundary; authorization scope is always re-resolved per request. */
final class PublicContentCursor {
 private static final int MAX_LENGTH=256;
 private PublicContentCursor(){}
 static String encode(Instant publishedAt,UUID contentId){
  String payload="v1|"+publishedAt+"|"+contentId;
  return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
 }
 static Boundary decode(String cursor){
  if(cursor==null||cursor.isBlank())return null;
  if(cursor.length()>MAX_LENGTH)throw new IllegalArgumentException("cursor is too long");
  try{
   String payload=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8);
   String[] parts=payload.split("\\|",-1);
   if(parts.length!=3||!"v1".equals(parts[0]))throw new IllegalArgumentException("unsupported cursor");
   Instant at=Instant.parse(parts[1]); UUID id=UUID.fromString(parts[2]);
   if(!id.toString().equals(parts[2]))throw new IllegalArgumentException("invalid cursor identifier");
   return new Boundary(at,id);
  }catch(RuntimeException invalid){throw new IllegalArgumentException("invalid public content cursor",invalid);}
 }
 record Boundary(Instant publishedAt,UUID contentId){}
}
