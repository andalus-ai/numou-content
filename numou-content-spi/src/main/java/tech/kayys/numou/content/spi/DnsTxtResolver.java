package tech.kayys.numou.content.spi;

import java.util.List;

/** Infrastructure port for resolving TXT values; network access stays outside database transactions. */
@FunctionalInterface
public interface DnsTxtResolver {
    List<String> resolveTxt(String fullyQualifiedName);
}
