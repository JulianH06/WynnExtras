package julianh06.wynnextras.wynncraft.state;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Bounds;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Snapshot;
import julianh06.wynnextras.features.guildmap.data.TerritoryStore;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TerritoryState {
    private static final String TERRITORY_LIST_URL = "https://api.wynncraft.com/v3/guild/list/territory";
    private static final String GUILD_COLOR_URL = "https://athena.wynntils.com/cache/get/territoryList";
    private static final long FETCH_RETRY_MS = 60_000L;
    private static final long COLOR_REFRESH_MS = 120_000L;
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private static final Map<String, String> DEFENSES = new ConcurrentHashMap<>();
    private static final AtomicBoolean FETCHING = new AtomicBoolean(false);
    private static volatile Map<String, TerritoryBounds> territories = Map.of();
    private static volatile long lastFetchAttempt;
    private static boolean loggedFailure;
    private static Map<String, TerritoryBounds> cachedTerritories = Map.of();
    private static double cachedX = Double.NaN;
    private static double cachedZ = Double.NaN;
    private static String cachedCurrentTerritory;
    private static volatile long lastSuccess;
    private static volatile long lastColorFetch;
    private static volatile String status = "Waiting for data";
    private static volatile Map<String, Map<String, Long>> baseGeneration = Map.of();
    // Stored amount and limit per territory and resource type, for every guild
    private static volatile Map<String, Map<String, long[]>> storage = Map.of();

    private TerritoryState() {}

    public static long baseGeneration(String territory, String type) {
        Map<String, Long> bases = baseGeneration.get(territory);

        if (bases == null) {
            return -1;
        }

        return bases.getOrDefault(type, -1L);
    }

    /** {stored, limit} of a territory's resource type from the API, or null when unknown */
    public static long[] storage(String territory, String type) {
        Map<String, long[]> byType = storage.get(territory);

        if (byType == null) {
            return null;
        }

        return byType.get(type);
    }

    public static void initialize() {
        fetchIfNeeded();
    }

    public static Optional<String> currentTerritory() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return Optional.empty();
        if (territories.isEmpty()) fetchIfNeeded();

        double x = client.player.getX();
        double z = client.player.getZ();
        Map<String, TerritoryBounds> currentTerritories = territories;
        if (currentTerritories != cachedTerritories || x != cachedX || z != cachedZ) {
            cachedTerritories = currentTerritories;
            cachedX = x;
            cachedZ = z;
            cachedCurrentTerritory = null;
            for (Map.Entry<String, TerritoryBounds> entry : currentTerritories.entrySet()) {
                if (!entry.getValue().contains(x, z)) continue;
                cachedCurrentTerritory = entry.getKey();
                break;
            }
        }
        return Optional.ofNullable(cachedCurrentTerritory).or(WarState::territory);
    }

    public static Optional<TerritoryCenter> center(String territory) {
        TerritoryBounds bounds = territories.get(territory);
        if (bounds == null) {
            fetchIfNeeded();
            return Optional.empty();
        }
        return Optional.of(new TerritoryCenter((bounds.startX + bounds.endX) / 2.0,
                (bounds.startZ + bounds.endZ) / 2.0));
    }

    public static Optional<String> defense(String territory) {
        return territory == null ? Optional.empty() : Optional.ofNullable(DEFENSES.get(territory));
    }

    public static void cacheDefense(String territory, String defense) {
        if (territory != null && !territory.isBlank() && defense != null && !defense.isBlank()) {
            DEFENSES.put(territory, defense);
        }
    }

    public static void refresh(long maxAgeMs) {
        long now = System.currentTimeMillis();
        if (now - lastSuccess < maxAgeMs) { 
            return;
        }

        // Back off
        if (now - lastFetchAttempt < Math.min(FETCH_RETRY_MS, Math.max(2_000L, maxAgeMs))) {
            return;
        }

        fetch(now);
    }

    public static String status() {
        return status;
    }

    private static void fetchIfNeeded() {
        if (!territories.isEmpty()) return;
        long now = System.currentTimeMillis();

        if (now - lastFetchAttempt < FETCH_RETRY_MS) {
            return;
        }

        fetch(now);
    }

    private static void fetch(long now) {
        if (!FETCHING.compareAndSet(false, true)) {
            return;
        }

        lastFetchAttempt = now;

        if (now - lastColorFetch > COLOR_REFRESH_MS) {
            lastColorFetch = now;
            fetchGuildColors();
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TERRITORY_LIST_URL))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();

        HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("Territory API returned " + response.statusCode());
                    }
                    return parseTerritories(response.body());
                })
                .thenAccept(parsed -> {
                    if (parsed.isEmpty()) return;
                    territories = parsed;
                    loggedFailure = false;
                    lastSuccess = System.currentTimeMillis();
                    status = "updated " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
                })
                .exceptionally(exception -> {
                    status = "API unavailable";
                    if (!loggedFailure) {
                        loggedFailure = true;
                        WynnExtras.LOGGER.warn("Failed to load territory data", exception);
                    }
                    return null;
                })
                .whenComplete((ignored, exception) -> FETCHING.set(false));
    }

    private static Map<String, TerritoryBounds> parseTerritories(String body) {
        Map<String, TerritoryBounds> parsed = new HashMap<>();
        Map<String, Snapshot> snapshots = new HashMap<>();
        Map<String, Bounds> areas = new HashMap<>();
        Map<String, Map<String, Long>> bases = new HashMap<>();
        Map<String, Map<String, long[]>> stores = new HashMap<>();
        Instant observed = Instant.now();
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            try {
                JsonObject data = entry.getValue().getAsJsonObject();
                JsonObject location = data.getAsJsonObject("location");
                if (location == null) continue;
                JsonArray start = location.getAsJsonArray("start");
                JsonArray end = location.getAsJsonArray("end");
                if (start == null || end == null || start.size() < 2 || end.size() < 2) continue;

                int firstX = start.get(0).getAsInt();
                int firstZ = start.get(1).getAsInt();
                int secondX = end.get(0).getAsInt();
                int secondZ = end.get(1).getAsInt();
                parsed.put(entry.getKey(), new TerritoryBounds(
                        Math.min(firstX, secondX), Math.min(firstZ, secondZ),
                        Math.max(firstX, secondX), Math.max(firstZ, secondZ)));
                areas.put(entry.getKey(), new Bounds(
                        Math.min(firstX, secondX), Math.min(firstZ, secondZ),
                        Math.max(firstX, secondX), Math.max(firstZ, secondZ)));
                snapshots.put(entry.getKey(), parseSnapshot(data, observed));
                bases.put(entry.getKey(), parseBases(data));
                stores.put(entry.getKey(), parseStorage(data));
            } catch (RuntimeException ignored) {}
        }

        if (!bases.isEmpty()) {
            baseGeneration = bases;
            storage = stores;
        }
        if (!areas.isEmpty()) {
            TerritoryStore.INSTANCE.replaceSource(TerritoryStore.API, snapshots, areas);
        }

        return parsed;
    }

    private static Map<String, Long> parseBases(JsonObject t) {
        Map<String, Long> bases = new HashMap<>();

        if (!(t.get("resources") instanceof JsonArray res)) {
            return bases;
        }

        for (JsonElement element : res) {
            if (!(element instanceof JsonObject r) || string(r, "type") == null) {
                continue;
            }

            long base = number(r, "baseGeneration");

            if (base >= 0) {
                bases.put(normalizeResource(string(r, "type")), base);
            }
        }

        return bases;
    }

    private static Map<String, long[]> parseStorage(JsonObject t) {
        Map<String, long[]> stores = new HashMap<>();

        if (!(t.get("resources") instanceof JsonArray res)) {
            return stores;
        }

        for (JsonElement element : res) {
            if (!(element instanceof JsonObject r) || string(r, "type") == null) {
                continue;
            }

            long stored = number(r, "stored");
            long limit = number(r, "limit");

            if (stored >= 0 && limit > 0) {
                stores.put(normalizeResource(string(r, "type")), new long[]{stored, limit});
            }
        }

        return stores;
    }

    private static String normalizeResource(String type) {
        switch (type) {
            case "CROP":
                return "CROPS";

            case "EMERALD":
                return "EMERALDS";

            default:
                return type;
        }
    }

    private static Snapshot parseSnapshot(JsonObject t, Instant observed) {
        String guildName = null, prefix = null, color = null;

        if (t.get("guild") instanceof JsonObject guild && string(guild, "name") != null) {
            guildName = string(guild, "name");
            prefix = string(guild, "prefix");
            if (prefix == null) prefix = "";
            color = string(guild, "color");
        }

        Instant acquired = observed;
        String acquiredText = string(t, "acquired");

        if (acquiredText != null) {
            try {
                acquired = Instant.parse(acquiredText);
            } catch (DateTimeParseException notInstant) {
                try {
                    acquired = java.time.OffsetDateTime.parse(acquiredText).toInstant();
                } catch (DateTimeParseException ignored) { ; }
            }
        }

        List<String> routes = new ArrayList<>();

        if (t.get("links") instanceof JsonArray links) {
            for (JsonElement link : links) if (link.isJsonPrimitive()) routes.add(link.getAsString());
        }

        List<ResourceInfo> resources = new ArrayList<>();

        if (t.get("resources") instanceof JsonArray res) {
            for (JsonElement element : res) {
                if (!(element instanceof JsonObject r)) {
                    continue;
                }

                String type = string(r, "type");
                
                if (type == null) {
                    continue;
                }

                long generation = Math.max(0, number(r, "generation"));
                long stored = number(r, "stored");
                
                if (generation == 0 && stored <= 0) {
                    continue;
                }
                
                String normalized = switch (type) {
                    case "CROP" -> "CROPS";
                    case "EMERALD" -> "EMERALDS";
                    default -> type;
                };

                ResourceInfo re = new ResourceInfo(normalized, generation, stored, number(r, "limit"));

                resources.add(re);
            }
        }

        boolean hq = t.get("hq") != null && t.get("hq").isJsonPrimitive() && t.get("hq").getAsBoolean();
        return new Snapshot(TerritoryStore.API, observed, guildName, prefix, color, acquired, hq,
                List.copyOf(routes), title(string(t, "treasury")), title(string(t, "defences")), List.copyOf(resources));
    }

    private static void fetchGuildColors() {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(GUILD_COLOR_URL))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();

        HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenAccept(response -> {
                    if (response.statusCode() != 200) {
                        return;
                    }

                    JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                    
                    for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                        if (!(entry.getValue() instanceof JsonObject t) || !(t.get("guild") instanceof JsonObject guild)) {
                            continue;
                        }

                        String prefix = string(guild, "prefix");
                        String color = string(guild, "color");

                        if (prefix != null && !prefix.isEmpty() && color != null && color.length() == 7) {
                            TerritoryStore.INSTANCE.setGuildColor(prefix, color);
                        }
                    }
                })
                .exceptionally(exception -> null);
    }

    private static String string(JsonObject o, String name) {
        JsonElement e = o.get(name);

        String str;

        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            str = e.getAsString();
        } else {
            str = null;
        }

        return str;
    }

    private static long number(JsonObject o, String name) {
        JsonElement e = o.get(name);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return -1;
        try { return e.getAsLong(); } catch (NumberFormatException ex) { return -1; }
    }

    // Normalise
    public static String title(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }

        return String.join(" ", Arrays.stream(s.replace('_', ' ').trim().split("\\s+"))
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1).toLowerCase(Locale.ROOT))
                .toList());
    }

    public record TerritoryCenter(double x, double z) {}

    private record TerritoryBounds(int startX, int startZ, int endX, int endZ) {
        private boolean contains(double x, double z) {
            return x >= startX && x <= endX && z >= startZ && z <= endZ;
        }
    }
}
