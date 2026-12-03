package julianh06.wynnextras.wynncraft.codec;

import java.util.List;
import java.util.Objects;

/** Ordered WynnBuilder data versions. Full-build links store an index into this list. */
public final class WynnBuilderVersions {
    private static final List<String> BOOTSTRAP_VERSIONS = List.of(
            "2.0.1.1", "2.0.1.2", "2.0.2.1", "2.0.2.3", "2.0.3.1", "2.0.4.1", "2.0.4.3", "2.0.4.4",
            "2.1.0.0", "2.1.0.1", "2.1.1.0", "2.1.1.1", "2.1.1.2", "2.1.1.3", "2.1.1.4", "2.1.1.5",
            "2.1.1.6", "2.1.1.7", "2.1.2.0", "2.1.3.0", "2.1.3.4", "2.1.4.0", "2.1.5.0", "2.1.6.0",
            "2.2.0.0", "2.2.0.7", "2.2.0.12", "2.2.0.14", "2.2.0.19", "2.2.0.21", "2.2.0.31",
            "2.2.1.0", "2.2.2.0", "2.2.3.0", "2.2.4.0", "2.2.5.0");
    private static volatile List<String> versions = BOOTSTRAP_VERSIONS;

    private WynnBuilderVersions() {}

    public static String byIndex(int index) {
        List<String> snapshot = versions;
        return index >= 0 && index < snapshot.size() ? snapshot.get(index) : null;
    }

    public static String latest() {
        return versions.getLast();
    }

    public static int latestIndex() {
        return versions.size() - 1;
    }

    public static List<String> all() {
        return versions;
    }

    public static synchronized boolean install(List<String> candidate) {
        List<String> validated = validated(candidate, versions);
        if (validated == null) return false;
        versions = validated;
        return true;
    }

    public static synchronized boolean isValid(List<String> candidate) {
        return validated(candidate, versions) != null;
    }

    private static List<String> validated(List<String> candidate, List<String> installed) {
        List<String> validated = List.copyOf(candidate == null ? List.of() : candidate.stream()
                .filter(Objects::nonNull).map(String::trim).filter(value -> !value.isEmpty()).toList());
        return validated.size() >= installed.size()
                && validated.subList(0, installed.size()).equals(installed)
                ? validated : null;
    }
}
