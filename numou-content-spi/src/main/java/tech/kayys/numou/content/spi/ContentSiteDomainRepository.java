package tech.kayys.numou.content.spi;

import java.util.Optional;

/** Resolves only active sites with a verified hostname binding. */
public interface ContentSiteDomainRepository {
    Optional<ResolvedContentSite> findActiveSiteByVerifiedHostname(String normalizedHostname);
}
