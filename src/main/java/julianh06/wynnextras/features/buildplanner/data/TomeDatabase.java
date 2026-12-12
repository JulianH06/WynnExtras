package julianh06.wynnextras.features.buildplanner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;

public final class TomeDatabase {
    private static final Pattern ROMAN_TIER =
            Pattern.compile("\\b(V|IV|III|II|I)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> SUPPORTED_IDS = Set.of(
            "hpBonus", "eDefPct", "tDefPct", "wDefPct", "fDefPct", "aDefPct",
            "mr", "ms", "ls", "hprRaw", "hprPct", "spd", "damPct", "mdRaw",
            "sdRaw", "mdPct", "sdPct", "eDamPct", "tDamPct", "wDamPct", "fDamPct",
            "aDamPct", "ref", "healPct", "eSteal", "lb", "spPct1", "spPct2",
            "spPct3", "spPct4", "str", "dex", "int", "def", "agi", "sprint",
            "sprintReg", "thorns");
    private static final Set<String> SKILL_IDS = Set.of("str", "dex", "int", "def", "agi");
    private static final TomeDatabase INSTANCE = new TomeDatabase();

    private final Map<VersionKey, Snapshot> snapshots = new ConcurrentHashMap<>();

    private TomeDatabase() {}

    private Snapshot snapshot(String version) {
        return snapshots.computeIfAbsent(
                new VersionKey(version, WynnBuilderDataFiles.revision(version)), key -> load(key.version));
    }

    private Snapshot load(String version) {
        List<WynnTome> loaded = parse(version);
        Map<String, WynnTome> names = new LinkedHashMap<>();
        Map<Integer, WynnTome> ids = new LinkedHashMap<>();
        for (WynnTome tome : loaded) {
            names.put(tome.displayName().toLowerCase(Locale.ROOT), tome);
            if (!tome.alias().isBlank()) names.putIfAbsent(tome.alias().toLowerCase(Locale.ROOT), tome);
            ids.put(tome.id(), tome);
        }
        Map<Integer, Integer> redirects = new LinkedHashMap<>();
        JsonObject root = WynnBuilderDataFiles.read(version, WynnBuilderDataFiles.File.TOMES).getAsJsonObject();
        for (JsonElement element : root.getAsJsonArray("tomes")) {
            try {
                JsonObject source = element.getAsJsonObject();
                if (source.has("remapID") && source.has("id")) {
                    redirects.put(source.get("id").getAsInt(), source.get("remapID").getAsInt());
                }
            } catch (RuntimeException exception) {
                PlannerLog.LOGGER.debug("Skipping broken WynnBuilder tome redirect.", exception);
            }
        }
        redirects.forEach((id, target) -> {
            WynnTome tome = resolveRedirect(ids, redirects, target);
            if (tome != null) ids.put(id, tome);
        });
        return new Snapshot(List.copyOf(loaded), Map.copyOf(names), Map.copyOf(ids));
    }

    private static WynnTome resolveRedirect(
            Map<Integer, WynnTome> tomes, Map<Integer, Integer> redirects, int target
    ) {
        for (int guard = 0; guard < 32; guard++) {
            WynnTome tome = tomes.get(target);
            if (tome != null) return tome;
            Integer next = redirects.get(target);
            if (next == null || next == target) return null;
            target = next;
        }
        return null;
    }

    public static TomeDatabase getInstance() {
        return INSTANCE;
    }

    public WynnTome get(String name) {
        return get(WynnBuilderVersions.latest(), name);
    }

    public WynnTome get(String version, String name) {
        return name == null ? null : snapshot(version).byName.get(name.toLowerCase(Locale.ROOT));
    }

    public WynnTome get(int id) {
        return get(WynnBuilderVersions.latest(), id);
    }

    public WynnTome get(String version, int id) {
        return snapshot(version).byId.get(id);
    }

    public List<WynnTome> search(String type, String query) {
        String normalizedType = type == null ? "" : type;
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return snapshot(WynnBuilderVersions.latest()).tomes.stream()
                .filter(tome -> tome.type().equals(normalizedType))
                .filter(tome -> normalizedQuery.isEmpty()
                        || tome.displayName().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                        || tome.alias().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                .sorted(searchOrder())
                .toList();
    }

    static Comparator<WynnTome> searchOrder() {
        return Comparator.comparingInt((WynnTome tome) -> rarityRank(tome.tier()))
                .thenComparing(
                        Comparator.comparingInt(
                                (WynnTome tome) -> romanTier(tome.displayName())).reversed())
                .thenComparing(Comparator.comparingInt(WynnTome::level).reversed())
                .thenComparing(WynnTome::displayName, String.CASE_INSENSITIVE_ORDER);
    }

    private static int rarityRank(String rarity) {
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "mythic" -> 0;
            case "fabled" -> 1;
            case "legendary" -> 2;
            case "rare" -> 3;
            case "unique" -> 4;
            default -> 5;
        };
    }

    private static int romanTier(String name) {
        Matcher matcher = ROMAN_TIER.matcher(name);
        if (!matcher.find()) {
            return 0;
        }
        return switch (matcher.group(1).toUpperCase(Locale.ROOT)) {
            case "V" -> 5;
            case "IV" -> 4;
            case "III" -> 3;
            case "II" -> 2;
            default -> 1;
        };
    }

    private static List<WynnTome> parse(String version) {
        try {
            JsonObject root = WynnBuilderDataFiles.read(version,
                    WynnBuilderDataFiles.File.TOMES).getAsJsonObject();
            List<WynnTome> result = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("tomes")) {
                try {
                    JsonObject source = element.getAsJsonObject();
                    if (source.has("remapID")
                            || "DEPRECATED".equalsIgnoreCase(string(source, "restrict"))) {
                        continue;
                    }
                    JsonElement fixId = source.get("fixID");
                    if (fixId != null && (!fixId.isJsonPrimitive()
                            || !fixId.getAsJsonPrimitive().isBoolean())) {
                        throw new IllegalArgumentException("Invalid fixID");
                    }
                    boolean fixedIdentifications = fixId != null && fixId.getAsBoolean();
                    Map<String, Integer> ids = new LinkedHashMap<>();
                    for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
                        if (entry.getValue().isJsonPrimitive()
                                && entry.getValue().getAsJsonPrimitive().isNumber()
                                && SUPPORTED_IDS.contains(entry.getKey())) {
                            int value = entry.getValue().getAsInt();
                            if (!fixedIdentifications && !SKILL_IDS.contains(entry.getKey())) {
                                value = WynnBuilderIdentifications.maximumRoll(entry.getKey(), value);
                            }
                            ids.put(WynnBuilderIdentifications.name(entry.getKey()), value);
                        }
                    }
                    result.add(new WynnTome(
                            source.get("id").getAsInt(),
                            string(source, "displayName"),
                            string(source, "alias"),
                            string(source, "type"),
                            string(source, "tier"),
                            source.has("lvl") ? source.get("lvl").getAsInt() : 0,
                            ids));
                } catch (RuntimeException exception) {
                    PlannerLog.LOGGER.debug("Skipping broken WynnBuilder tome entry.", exception);
                }
            }
            return result;
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Could not load the current WynnBuilder tome database", exception);
        }
    }

    private static String string(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsString() : "";
    }

    private record Snapshot(List<WynnTome> tomes, Map<String, WynnTome> byName, Map<Integer, WynnTome> byId) {}
    private record VersionKey(String version, long revision) {}
}
