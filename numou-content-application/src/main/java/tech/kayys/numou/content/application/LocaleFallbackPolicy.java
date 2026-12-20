package tech.kayys.numou.content.application;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Exact locale -> progressively less-specific locale tags -> site default -> base revision. */
public final class LocaleFallbackPolicy {
    private static final Pattern LOCALE = Pattern.compile("[A-Za-z]{2,8}(?:-[A-Za-z0-9]{1,8})*");
    public List<String> candidates(String requestedLocale, String siteDefaultLocale) {
        String requested = normalize(requestedLocale);
        String siteDefault = normalize(siteDefaultLocale);
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        String candidate = requested;
        candidates.add(candidate);
        int separator;
        while ((separator = candidate.lastIndexOf('-')) > 0) {
            candidate = candidate.substring(0, separator);
            candidates.add(candidate);
        }
        candidates.add(siteDefault);
        return List.copyOf(candidates);
    }
    public String normalize(String locale) {
        Objects.requireNonNull(locale, "locale");
        String normalized = locale.trim().replace('_', '-');
        if (!LOCALE.matcher(normalized).matches())
            throw new IllegalArgumentException("Invalid locale tag");
        return normalized.toLowerCase(Locale.ROOT);
    }
}
