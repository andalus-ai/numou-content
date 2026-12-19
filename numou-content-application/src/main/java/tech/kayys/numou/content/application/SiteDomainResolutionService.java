package tech.kayys.numou.content.application;

import tech.kayys.numou.content.spi.ContentSiteDomainRepository;
import tech.kayys.numou.content.spi.ResolvedContentSite;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/** Converts an untrusted Host value into a trusted site only through a verified domain record. */
public final class SiteDomainResolutionService {
    private static final Pattern HOST = Pattern.compile("(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)(?:\\\\.(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?))*");
    private final ContentSiteDomainRepository repository;
    public SiteDomainResolutionService(ContentSiteDomainRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }
    public Optional<ResolvedContentSite> resolve(String host) {
        return repository.findActiveSiteByVerifiedHostname(normalizeHost(host));
    }
    static String normalizeHost(String host) {
        Objects.requireNonNull(host, "host");
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        while (normalized.endsWith(".")) normalized = normalized.substring(0, normalized.length() - 1);
        if (!HOST.matcher(normalized).matches() || normalized.contains("..")
                || normalized.contains(":") || normalized.contains("/") || normalized.contains("@"))
            throw new IllegalArgumentException("Invalid hostname");
        return normalized;
    }
}
