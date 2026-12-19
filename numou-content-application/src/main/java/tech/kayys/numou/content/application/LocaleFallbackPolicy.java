package tech.kayys.numou.content.application;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Exact locale -> parent language -> site default; base revision is the final repository fallback. */
public final class LocaleFallbackPolicy {
    private static final Pattern LOCALE = Pattern.compile("[A-Za-z]{2,8}(?:-[A-Za-z0-9]{1,8})*");
    public List<String> candidates(String requestedLocale, String siteDefaultLocale) {
        String requested = normalize(requestedLocale);
        String siteDefault = normalize(siteDefaultLocale);
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        candidates.add(requested);
        int separator = requested.lastIndexOf('-');
        if (separator > 0) candidates.add(requested.substring(0, separator));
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
