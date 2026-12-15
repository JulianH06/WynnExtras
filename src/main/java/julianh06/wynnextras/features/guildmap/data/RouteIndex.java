package julianh06.wynnextras.features.guildmap.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.map.RoutePlanner;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Route indexing for throughput and future systems */
public final class RouteIndex {
    public enum Kind {
        UNIQUE,
        OBSERVED,
        REUSE,
        PREDICTED,
        GUESS
    }

    public record Resolved(List<String> path, Kind kind, int alternatives) {}

    private static final class Decision {
        String choice;
        int votes;
        int conflicts;

        Decision(String choice) {
            this.choice = choice;
        }

        boolean trusted() {
            return votes >= 2 && conflicts == 0;
        }
    }

    private static final class Saved {
        Map<String, List<String>> memory = new LinkedHashMap<>();
        Map<String, Decision> decisions = new HashMap<>();
        Map<String, Boolean> fastest = new HashMap<>();
    }

    private static final int MEMORY_LIMIT = 5000;
    private static final long CHECK_GAP_NANOS = 750_000_000L;
    private static final long CHECK_TIMEOUT_NANOS = 30_000_000_000L;
    private static final long SAVE_GAP_NANOS = 5_000_000_000L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Saved saved;
    private static boolean dirty;
    private static long savedAt;

    private static long cachedFor = -1;
    private static RoutePlanner planner;
    private static String headquarters;
    private static Map<String, Resolved> resolved = Map.of();
    private static final Map<String, List<List<String>>> candidates = new HashMap<>();
    private static final Map<String, String> signatures = new HashMap<>();
    private static final Set<String> needsCheck = new LinkedHashSet<>();
    private static final Map<String, String> readFor = new HashMap<>();
    private static String checking;
    private static long checkStartedAt, lastCheckAt;
    private static final int ASK_ABOVE = 4;
    private static boolean approved, declined;
    private static int revision;

    private RouteIndex() {}

    // Queries

    public static synchronized Resolved route(String territory) {
        return resolved.get(territory);
    }

    public static synchronized Map<String, Resolved> routes() {
        return resolved;
    }

    public static synchronized Map<String, Integer> throughput() {
        Map<String, Integer> counts = new HashMap<>();

        for (Resolved r : resolved.values()) {
            for (int i = 1; i < r.path().size(); i++) {
                counts.merge(r.path().get(i), 1, Integer::sum);
            }
        }

        return counts;
    }

    public static synchronized int revision() {
        return revision;
    }

    public static synchronized boolean needsApproval() {
        return needsCheck.size() > ASK_ABOVE && !approved && !declined;
    }

    public static synchronized void approve() {
        approved = true;
    }

    public static synchronized void decline() {
        declined = true;
    }

    public static synchronized void askAgain() {
        declined = false;
    }

    public static synchronized int pendingChecks() {
        return needsCheck.size();
    }

    public static synchronized boolean pending() {
        return !needsCheck.isEmpty() || checking != null;
    }

    // Resolving

    public static synchronized void update() {
        long version = (long) TerritoryStore.INSTANCE.version() << 32 | GuildProfile.version() & 0xFFFFFFFFL;

        if (version == cachedFor) {
            return;
        }

        cachedFor = version;
        load();
        List<TerritoryView> views = TerritoryStore.INSTANCE.resolve();
        String tag = GuildProfile.tag();
        headquarters = null;

        for (TerritoryView t : views) {
            if ((tag == null || tag.isEmpty()) && GuildProfile.owns(t) && t.prefix() != null && !t.prefix().isEmpty()) {
                tag = t.prefix();
            }
        }

        if (tag == null || tag.isEmpty()) {
            resolved = Map.of();
            needsCheck.clear();

            return;
        }

        List<String> own = new ArrayList<>();

        for (TerritoryView t : views) {
            if (!tag.equalsIgnoreCase(t.prefix())) {
                continue;
            }

            own.add(t.name());

            if (t.headquarters()) {
                headquarters = t.name();
            }
        }

        if (headquarters == null) {
            resolved = Map.of();
            needsCheck.clear();

            return;
        }

        planner = new RoutePlanner(views, tag);
        Map<String, Resolved> next = new HashMap<>();
        candidates.clear();
        signatures.clear();
        needsCheck.clear();

        for (String territory : own) {
            if (territory.equals(headquarters)) {
                continue;
            }

            Resolved r = resolve(territory);

            if (r != null) {
                next.put(territory, r);
            }
        }

        resolved = next;
        revision++;
    }

    private static Resolved resolve(String territory) {
        boolean fastest = Boolean.TRUE.equals(saved.fastest.get(territory));
        List<List<String>> ties = planner.allCheapest(territory, headquarters, fastest);

        if (ties.isEmpty()) {
            return null;
        }

        String signature = signature(territory, fastest, ties);
        candidates.put(territory, ties);
        signatures.put(territory, signature);
        List<String> remembered = saved.memory.get(signature);

        if (remembered != null) {
            return new Resolved(remembered, Kind.REUSE, ties.size());
        }

        if (ties.size() == 1) {
            return new Resolved(ties.getFirst(), Kind.UNIQUE, 1);
        }

        List<String> predicted = walk(ties, fastest, null);

        if (predicted != null) {
            return new Resolved(predicted, Kind.PREDICTED, ties.size());
        }

        if (!signature.equals(readFor.get(territory))) {
            needsCheck.add(territory);
        }

        List<String> astar = planner.astar(territory, headquarters, fastest);

        return new Resolved(walk(ties, fastest, astar), Kind.GUESS, ties.size());
    }

    private static List<String> walk(List<List<String>> ties, boolean fastest, List<String> fallback) {
        boolean strict = fallback == null;
        List<List<String>> left = ties;

        for (int at = 0; left.size() > 1; at++) {
            Set<String> options = nextHops(left, at);

            if (options.size() < 2) {
                continue;
            }

            Decision d = saved.decisions.get(decisionKey(left.getFirst().get(at), fastest, options));
            boolean usable = d != null && options.contains(d.choice) && (d.trusted() || !strict && d.votes > d.conflicts);

            if (!usable && strict) {
                return null;
            }

            String choice = left.getFirst().get(at + 1);

            if (usable) {
                choice = d.choice;
            } else if (at + 1 < fallback.size() && options.contains(fallback.get(at + 1))
                    && fallback.subList(0, at + 1).equals(left.getFirst().subList(0, at + 1))) {
                choice = fallback.get(at + 1);
            }

            String chosen = choice;
            int step = at + 1;
            left = left.stream().filter(r -> r.get(step).equals(chosen)).toList();
        }

        return left.getFirst();
    }

    private static Set<String> nextHops(List<List<String>> routes, int at) {
        Set<String> hops = new TreeSet<>();

        for (List<String> r : routes) {
            if (at + 1 < r.size()) {
                hops.add(r.get(at + 1));
            }
        }

        return hops;
    }

    private static String signature(String territory, boolean fastest, List<List<String>> ties) {
        List<String> routes = new ArrayList<>();

        for (List<String> r : ties) {
            routes.add(String.join(">", r));
        }

        Collections.sort(routes);

        return territory + "|" + headquarters + "|" + style(fastest) + "|" + String.join(";", routes);
    }

    private static String decisionKey(String at, boolean fastest, Set<String> options) {
        return at + "|" + headquarters + "|" + style(fastest) + "|" + String.join(",", options);
    }

    private static String style(boolean fastest) {
        if (fastest) {
            return "F";
        }

        return "C";
    }

    // Learning from the game

    public static synchronized void observed(String territory, TerritorySession.Route route) {
        load();

        if (territory.equals(checking)) {
            checking = null;
        }

        if (planner == null || headquarters == null || route.path().isEmpty() || territory.equals(headquarters)) {
            return;
        }

        if (!Boolean.valueOf(route.fastest()).equals(saved.fastest.get(territory))) {
            saved.fastest.put(territory, route.fastest());
            dirty = true;
        }

        List<String> path = fullPath(territory, route.path());
        List<List<String>> ties = planner.allCheapest(territory, headquarters, route.fastest());

        if (ties.isEmpty() || !path.getLast().equals(headquarters)) {
            return;
        }

        String signature = signature(territory, route.fastest(), ties);
        readFor.put(territory, signature);
        needsCheck.remove(territory);

        if (!ties.contains(path)) {
            WynnExtras.LOGGER.info("[GuildMap] {}'s route is none of the {} cheapest ones; remembered as read", territory, ties.size());
        }

        if (ties.size() > 1 || !ties.contains(path)) {
            remember(signature, path);
        }

        if (ties.contains(path)) {
            learn(ties, path, route.fastest());
        }

        Map<String, Resolved> next = new HashMap<>(resolved);
        next.put(territory, new Resolved(path, Kind.OBSERVED, ties.size()));
        resolved = next;
        revision++;
        dirty = true;
    }

    private static List<String> fullPath(String territory, List<String> lore) {
        List<String> steps = new ArrayList<>(lore);

        if (!steps.isEmpty() && steps.getFirst().equals(headquarters) && !steps.getLast().equals(headquarters)) {
            Collections.reverse(steps);
        }

        List<String> path = new ArrayList<>();
        path.add(territory);

        for (String step : steps) {
            if (!step.equals(territory)) {
                path.add(step);
            }
        }

        return List.copyOf(path);
    }

    private static void remember(String signature, List<String> path) {
        saved.memory.remove(signature);
        saved.memory.put(signature, path);

        while (saved.memory.size() > MEMORY_LIMIT) {
            saved.memory.remove(saved.memory.keySet().iterator().next());
        }
    }

    private static void learn(List<List<String>> ties, List<String> path, boolean fastest) {
        List<List<String>> left = ties;

        for (int at = 0; left.size() > 1; at++) {
            Set<String> options = nextHops(left, at);
            String taken = path.get(at + 1);

            if (options.size() >= 2) {
                String key = decisionKey(path.get(at), fastest, options);
                Decision d = saved.decisions.get(key);

                if (d == null) {
                    saved.decisions.put(key, new Decision(taken));
                    saved.decisions.get(key).votes = 1;
                } else if (d.choice.equals(taken)) {
                    d.votes++;
                } else {
                    d.conflicts++;
                    d.choice = taken;
                    WynnExtras.LOGGER.info("[GuildMap] Route branch at {} went to {} this time; it is read in game from now on",
                            path.get(at), taken);
                }
            }

            int step = at + 1;
            left = left.stream().filter(r -> r.get(step).equals(taken)).toList();
        }
    }

    // Reading in game

    public static synchronized void tick(boolean mapOpen) {
        long now = System.nanoTime();

        if (mapOpen) {
            update();
        }

        if (dirty && now - savedAt > SAVE_GAP_NANOS) {
            save();
        }

        if (checking != null && now - checkStartedAt > CHECK_TIMEOUT_NANOS) {
            WynnExtras.LOGGER.info("[GuildMap] No route read for {}; skipped until its tie changes", checking);
            readFor.put(checking, signatures.get(checking));
            needsCheck.remove(checking);
            checking = null;
        }

        if (!mapOpen || checking != null || needsCheck.isEmpty() || now - lastCheckAt < CHECK_GAP_NANOS) {
            return;
        }

        if (needsCheck.size() > ASK_ABOVE && !approved) {
            return;
        }

        if (!TerritorySession.idle() || GuildProfile.busy() || !GuildProfile.canManageTerritories()) {
            return;
        }

        String territory = needsCheck.iterator().next();
        checking = territory;
        checkStartedAt = now;
        lastCheckAt = now;
        WynnExtras.LOGGER.info("[GuildMap] Reading {}'s trading route ({} ties, {} territories left)", territory,
                candidates.getOrDefault(territory, List.of()).size(), needsCheck.size());
        TerritorySession.indexRoute(territory);
    }

    // Saving

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("wynnextras").resolve("guildmap_routes.json");
    }

    private static void load() {
        if (saved != null) {
            return;
        }

        saved = new Saved();

        try {
            if (Files.exists(file())) {
                Saved read = GSON.fromJson(Files.readString(file()), Saved.class);

                if (read != null) {
                    if (read.memory != null) {
                        saved.memory.putAll(read.memory);
                    }

                    if (read.decisions != null) {
                        saved.decisions.putAll(read.decisions);
                    }

                    if (read.fastest != null) {
                        saved.fastest.putAll(read.fastest);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            WynnExtras.LOGGER.warn("[GuildMap] Could not read the route memory: {}", e.getMessage());
        }
    }

    private static void save() {
        dirty = false;
        savedAt = System.nanoTime();

        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(saved));
        } catch (IOException e) {
            WynnExtras.LOGGER.warn("[GuildMap] Could not save the route memory: {}", e.getMessage());
        }
    }
}
