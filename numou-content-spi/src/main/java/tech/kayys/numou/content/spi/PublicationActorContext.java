package tech.kayys.numou.content.spi;

/**
 * Trusted audit attribution supplied by the authenticated application boundary.
 *
 * <p>Values must be derived from a verified principal and trusted request/job
 * correlation context, never copied from arbitrary client payload fields.
 * Null values intentionally represent system work without an authenticated actor.
 */
public record PublicationActorContext(String actorId, String correlationId) {
    public PublicationActorContext {
        actorId = normalize(actorId, "actorId", 200);
        correlationId = normalize(correlationId, "correlationId", 128);
    }

    private static String normalize(String value, String name, int maxLength) {
        if (value == null) return null;
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > maxLength) {
            throw new IllegalArgumentException(name + " must contain 1.." + maxLength + " non-whitespace characters");
        }
        return normalized;
    }

    public static PublicationActorContext system(String correlationId) {
        return new PublicationActorContext(null, correlationId);
    }
}
