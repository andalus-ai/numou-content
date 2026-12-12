package tech.kayys.numou.content.application;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.PublicContent;
import tech.kayys.numou.content.spi.PublicContentRepository;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

/** Public delivery use case. HTTP adapters can use the stable ETag for conditional GETs. */
public final class PublicContentDeliveryService {
    private final PublicContentRepository repository;

    public PublicContentDeliveryService(PublicContentRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Optional<PublishedContentResponse> findBySlug(TenantId tenantId, String slug) {
        Objects.requireNonNull(tenantId, "tenantId");
        if (slug == null || slug.isBlank() || slug.length() > 500) {
            throw new IllegalArgumentException("slug must contain 1..500 characters");
        }
        return repository.findPublishedBySlug(tenantId, slug)
                .map(content -> new PublishedContentResponse(content, etag(content)));
    }

    private String etag(PublicContent content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            update(digest, content.contentId());
            update(digest, Integer.toString(content.revisionNumber()));
            update(digest, content.slug());
            update(digest, content.title());
            update(digest, content.body());
            update(digest, content.publishedAt().toString());
            return "\"" + HexFormat.of().formatHex(digest.digest()) + "\"";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", impossible);
        }
    }

    private void update(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }

    public record PublishedContentResponse(PublicContent content, String etag) {
        public PublishedContentResponse {
            Objects.requireNonNull(content);
            Objects.requireNonNull(etag);
        }
    }
}
