package julianh06.wynnextras.features.buildplanner.data;

import julianh06.wynnextras.wynncraft.state.CharacterClass;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;

public final class AspectDatabase {
    private static final Pattern HTML_TAG = Pattern.compile("<[^>]+>");
    private static final AspectDatabase INSTANCE = new AspectDatabase();

    private final Map<VersionKey, Snapshot> snapshots = new ConcurrentHashMap<>();

    private AspectDatabase() {}

    private Snapshot snapshot(String version) {
        return snapshots.computeIfAbsent(
                new VersionKey(version, WynnBuilderDataFiles.revision(version)), key -> load(key.version));
    }

    private Snapshot load(String version) {
        Map<CharacterClass, List<WynnAspect>> loaded = parse(version);
        Map<CharacterClass, Map<String, WynnAspect>> names = new EnumMap<>(CharacterClass.class);
        loaded.forEach((abilityClass, aspects) -> {
            Map<String, WynnAspect> classNames = new LinkedHashMap<>();
            aspects.forEach(aspect -> {
                classNames.put(aspect.displayName().toLowerCase(Locale.ROOT), aspect);
                aspect.aliases().forEach(alias -> classNames.putIfAbsent(alias.toLowerCase(Locale.ROOT), aspect));
            });
            names.put(abilityClass, Map.copyOf(classNames));
        });
        return new Snapshot(Map.copyOf(loaded), Map.copyOf(names));
    }

    public static AspectDatabase getInstance() {
        return INSTANCE;
    }

    public WynnAspect get(CharacterClass abilityClass, String name) {
        return get(WynnBuilderVersions.latest(), abilityClass, name);
    }

    public WynnAspect get(String version, CharacterClass abilityClass, String name) {
        if (name == null) {
            return null;
        }
        return snapshot(version).byName.getOrDefault(abilityClass, Map.of()).get(name.toLowerCase(Locale.ROOT));
    }

    public WynnAspect get(CharacterClass abilityClass, int id) {
        return get(WynnBuilderVersions.latest(), abilityClass, id);
    }

    public WynnAspect get(String version, CharacterClass abilityClass, int id) {
        return snapshot(version).byClass.getOrDefault(abilityClass, List.of()).stream()
                .filter(aspect -> aspect.id() == id).findFirst().orElse(null);
    }

    public List<WynnAspect> search(CharacterClass abilityClass, String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return snapshot(WynnBuilderVersions.latest()).byClass.getOrDefault(abilityClass, List.of()).stream()
                .filter(aspect -> normalized.isEmpty()
                        || aspect.displayName().toLowerCase(Locale.ROOT).contains(normalized)
                        || aspect.aliases().stream()
                                .anyMatch(alias -> alias.toLowerCase(Locale.ROOT).contains(normalized)))
                .sorted(Comparator
                        .comparingInt((WynnAspect aspect) -> rarityOrder(aspect.rarity()))
                        .thenComparing(WynnAspect::displayName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static Map<CharacterClass, List<WynnAspect>> parse(String version) {
        try {
            JsonObject root = WynnBuilderDataFiles.read(version,
                    WynnBuilderDataFiles.File.ASPECTS).getAsJsonObject();
            Map<CharacterClass, List<WynnAspect>> result =
                    new EnumMap<>(CharacterClass.class);
            for (CharacterClass abilityClass : CharacterClass.playableValues()) {
                JsonArray source = root.getAsJsonArray(abilityClass.displayName());
                List<WynnAspect> aspects = new ArrayList<>();
                if (source != null) {
                    for (JsonElement element : source) {
                        try {
                            aspects.add(parseAspect(abilityClass, element.getAsJsonObject()));
                        } catch (RuntimeException exception) {
                            PlannerLog.LOGGER.debug("Skipping malformed WynnBuilder aspect entry.", exception);
                        }
                    }
                }
                result.put(abilityClass, List.copyOf(aspects));
            }
            return result;
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Could not load the current WynnBuilder aspect database", exception);
        }
    }

    private static WynnAspect parseAspect(
            CharacterClass abilityClass, JsonObject source
    ) {
        List<String> aliases = new ArrayList<>();
        if (source.has("aliases") && source.get("aliases").isJsonArray()) {
            source.getAsJsonArray("aliases").forEach(alias -> aliases.add(alias.getAsString()));
        }
        List<WynnAspect.Tier> tiers = new ArrayList<>();
        for (JsonElement tierElement : source.getAsJsonArray("tiers")) {
            JsonObject tier = tierElement.getAsJsonObject();
            List<JsonObject> abilities = new ArrayList<>();
            JsonArray rawAbilities = tier.getAsJsonArray("abilities");
            if (rawAbilities != null) {
                rawAbilities.forEach(ability -> abilities.add(ability.getAsJsonObject()));
            }
            tiers.add(new WynnAspect.Tier(
                    tier.get("threshold").getAsInt(),
                    cleanDescription(tier.get("description").getAsString()),
                    abilities));
        }
        return new WynnAspect(
                abilityClass,
                source.get("displayName").getAsString(),
                source.get("id").getAsInt(),
                source.get("tier").getAsString(),
                aliases,
                tiers);
    }

    private static int rarityOrder(String rarity) {
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "mythic" -> 0;
            case "fabled" -> 1;
            case "legendary" -> 2;
            default -> 3;
        };
    }

    private static String cleanDescription(String value) {
        String withBreaks = value.replaceAll("(?i)</?br\\s*/?>", " ");
        return HTML_TAG.matcher(withBreaks)
                .replaceAll("")
                .replace("&emsp;", " ")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private record Snapshot(
            Map<CharacterClass, List<WynnAspect>> byClass,
            Map<CharacterClass, Map<String, WynnAspect>> byName
    ) {}
    private record VersionKey(String version, long revision) {}
}
