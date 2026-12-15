package julianh06.wynnextras.features.guildmap.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.data.TerritorySession.QuickAction;
import julianh06.wynnextras.features.guildmap.map.StaticEngine;
import julianh06.wynnextras.features.guildmap.map.TerritoryDefence;
import julianh06.wynnextras.features.guildmap.map.TerritoryEcon;
import julianh06.wynnextras.wynncraft.state.TerritoryState;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

public final class EconomyPreview {
    public record Change(String territory, QuickAction action, int from, int to) {}

    public record Outcome(Map<String, Long> production, Map<String, Long> usage, Map<String, Long> hqCapacity,
                          int territories) {
        public long net(String type) {
            return production.getOrDefault(type, 0L) - usage.getOrDefault(type, 0L);
        }
    }

    public record SavedInfo(String name, long savedAt, int changes, int claimChanges) {}

    private record State(Map<String, Map<String, Integer>> levels, Set<String> added, Set<String> removed, String hq) {
        static final State EMPTY = new State(Map.of(), Set.of(), Set.of(), null);
    }

    private static final class Saved {
        String name;
        long savedAt;
        Map<String, Map<String, Integer>> levels = new LinkedHashMap<>();
        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        String hq;
    }

    private static final class SavedFile {
        List<Saved> previews = new ArrayList<>();
    }

    private static final int HISTORY = 200;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static boolean active;
    private static State state = State.EMPTY;
    private static final Deque<State> undo = new ArrayDeque<>();
    private static final Deque<State> redo = new ArrayDeque<>();
    private static int version;
    private static List<Saved> saved;
    // The stash entry loaded for editing; saving under another name renames it
    private static String editing;

    private static long outcomeKey = Long.MIN_VALUE;
    private static Outcome before, after;
    private static int viewsVersion = -1;
    private static Map<String, TerritoryView> byName = Map.of();

    private EconomyPreview() {}

    public static synchronized boolean active() {
        return active;
    }

    public static synchronized void active(boolean on) {
        if (active != on) {
            active = on;
            version++;
        }
    }

    public static synchronized int version() {
        return version;
    }

    // Levels

    public static int baseline(String territory, QuickAction action) {
        if (!owned(territory)) {
            return 0;
        }

        return TerritorySession.queuedLevel(territory, action);
    }

    public static synchronized int level(String territory, QuickAction action) {
        Map<String, Integer> levels = state.levels().get(territory);

        if (levels != null && levels.containsKey(action.id())) {
            return levels.get(action.id());
        }

        return baseline(territory, action);
    }

    public static synchronized void set(String territory, QuickAction action, int level) {
        int target = Math.clamp(level, 0, TerritorySession.maxLevel(action));
        Map<String, Map<String, Integer>> levels = copy(state.levels());
        Map<String, Integer> own = new LinkedHashMap<>(levels.getOrDefault(territory, Map.of()));

        if (target == baseline(territory, action)) {
            own.remove(action.id());
        } else {
            own.put(action.id(), target);
        }

        if (own.isEmpty()) {
            levels.remove(territory);
        } else {
            levels.put(territory, Map.copyOf(own));
        }

        apply(new State(Map.copyOf(levels), state.added(), state.removed(), state.hq()));
    }

    private static long changesKey = Long.MIN_VALUE;
    private static List<Change> changes = List.of();

    /** Every level the preview changes, in territory and upgrade order */
    public static synchronized List<Change> changes() {
        long key = ((long) version * 31 + GuildProfile.version()) * 31 + TerritorySession.version();

        if (key != changesKey) {
            changesKey = key;
            changes = List.copyOf(computeChanges());
        }

        return changes;
    }

    private static List<Change> computeChanges() {
        List<Change> out = new ArrayList<>();
        List<String> territories = new ArrayList<>(state.levels().keySet());
        territories.sort(String.CASE_INSENSITIVE_ORDER);

        for (String territory : territories) {
            Map<String, Integer> levels = state.levels().get(territory);

            for (QuickAction action : TerritorySession.ACTIONS) {
                Integer to = levels.get(action.id());

                if (to == null) {
                    continue;
                }

                int from = baseline(territory, action);

                if (from != to) {
                    out.add(new Change(territory, action, from, to));
                }
            }
        }

        return out;
    }

    public static synchronized void revert(Change change) {
        set(change.territory(), change.action(), change.from());
    }

    // Claim

    public static boolean owned(String territory) {
        return GuildProfile.detail(territory) != null;
    }

    public static synchronized void toggleClaim(String territory) {
        Set<String> added = new LinkedHashSet<>(state.added());
        Set<String> removed = new LinkedHashSet<>(state.removed());
        Map<String, Map<String, Integer>> levels = copy(state.levels());

        if (owned(territory)) {
            if (!removed.remove(territory)) {
                removed.add(territory);
                levels.remove(territory);
            }
        } else if (!added.remove(territory)) {
            added.add(territory);
        } else {
            levels.remove(territory);
        }

        apply(new State(Map.copyOf(levels), Set.copyOf(added), Set.copyOf(removed), keptHq(added, removed)));
    }

    public static synchronized void setClaim(java.util.Collection<String> names, boolean include) {
        Set<String> added = new LinkedHashSet<>(state.added());
        Set<String> removed = new LinkedHashSet<>(state.removed());
        Map<String, Map<String, Integer>> levels = copy(state.levels());

        for (String territory : names) {
            boolean owned = owned(territory);

            if (include && owned) {
                removed.remove(territory);
            } else if (include) {
                added.add(territory);
            } else if (owned) {
                removed.add(territory);
                levels.remove(territory);
            } else {
                added.remove(territory);
                levels.remove(territory);
            }
        }

        apply(new State(Map.copyOf(levels), Set.copyOf(added), Set.copyOf(removed), keptHq(added, removed)));
    }

    public static synchronized Set<String> added() {
        return state.added();
    }

    public static synchronized Set<String> removed() {
        return state.removed();
    }

    public static synchronized boolean inClaim(String territory) {
        if (owned(territory)) {
            return !state.removed().contains(territory);
        }

        return state.added().contains(territory);
    }

    // Headquarters

    public static String gameHq() {
        for (GuildProfile.TerritoryDetail detail : GuildProfile.details()) {
            if (detail.headquarters()) {
                return detail.name();
            }
        }

        return null;
    }

    public static synchronized String hq() {
        if (state.hq() != null) {
            return state.hq();
        }

        String game = gameHq();

        if (game != null && state.removed().contains(game)) {
            return null;
        }

        return game;
    }

    public static synchronized boolean hqChanged() {
        return state.hq() != null && !state.hq().equals(gameHq());
    }

    public static synchronized void setHq(String territory) {
        if (territory == null || !inClaim(territory)) {
            return;
        }

        String hq = territory;

        if (territory.equals(gameHq())) {
            hq = null;
        }

        apply(new State(state.levels(), state.added(), state.removed(), hq));
    }

    public static synchronized void revertHq() {
        apply(new State(state.levels(), state.added(), state.removed(), null));
    }

    public static synchronized List<TerritoryView> simulate(List<TerritoryView> views) {
        String guild = GuildProfile.name();
        String tag = GuildProfile.tag();
        String color = "#55FF55";

        for (TerritoryView v : views) {
            if (GuildProfile.owns(v)) {
                color = v.color();

                if (tag == null || tag.isEmpty()) {
                    tag = v.prefix();
                }

                if (guild == null || guild.isEmpty()) {
                    guild = v.guild();
                }

                break;
            }
        }

        String hq = hq();
        List<TerritoryView> out = new ArrayList<>(views.size());

        for (TerritoryView v : views) {
            boolean isHq = v.name().equals(hq);

            if (state.added().contains(v.name())) {
                out.add(new TerritoryView(v.name(), v.area(), guild, tag, color, java.time.Instant.now(), isHq, v.routes(),
                        null, v.defences(), v.resources(), "preview"));
            } else if (state.removed().contains(v.name())) {
                out.add(new TerritoryView(v.name(), v.area(), "No guild", "", "#808080", null, false, v.routes(),
                        null, null, v.resources(), "preview"));
            } else if (owned(v.name()) && v.headquarters() != isHq) {
                out.add(new TerritoryView(v.name(), v.area(), v.guild(), v.prefix(), v.color(), v.acquired(), isHq,
                        v.routes(), v.treasury(), v.defences(), v.resources(), v.ownerSource()));
            } else {
                out.add(v);
            }
        }

        return out;
    }

    public static synchronized String mapSignature() {
        if (!active) {
            return "";
        }

        return state.added() + "|" + state.removed() + "|" + hq();
    }

    private static String keptHq(Set<String> added, Set<String> removed) {
        String hq = state.hq();

        if (hq == null) {
            return null;
        }

        if (owned(hq) && removed.contains(hq) || !owned(hq) && !added.contains(hq)) {
            return null;
        }

        return hq;
    }

    private static boolean isHq(String territory, boolean preview) {
        if (preview) {
            return territory.equals(hq());
        }

        return territory.equals(gameHq());
    }

    public static synchronized boolean claimChanged() {
        return !state.added().isEmpty() || !state.removed().isEmpty();
    }

    // History

    public static synchronized boolean undo() {
        if (undo.isEmpty()) {
            return false;
        }

        redo.push(state);
        state = undo.pop();
        version++;

        return true;
    }

    public static synchronized boolean redo() {
        if (redo.isEmpty()) {
            return false;
        }

        undo.push(state);
        state = redo.pop();
        version++;

        return true;
    }

    public static synchronized boolean canUndo() {
        return !undo.isEmpty();
    }

    public static synchronized boolean canRedo() {
        return !redo.isEmpty();
    }

    public static synchronized boolean empty() {
        return state.levels().isEmpty() && !claimChanged() && state.hq() == null;
    }

    public static synchronized void discard() {
        apply(State.EMPTY);
    }

    private static void apply(State next) {
        if (next.equals(state)) {
            return;
        }

        undo.push(state);

        while (undo.size() > HISTORY) {
            undo.removeLast();
        }

        redo.clear();
        state = next;
        version++;
    }

    // Commit
    public static synchronized String commitBlocker() {
        if (claimChanged()) {
            return "Territories were added or removed";
        }

        if (changes().isEmpty() && !hqChanged()) {
            return "Nothing to commit";
        }

        if (!changes().isEmpty() && !GuildProfile.canManageTerritories()) {
            return "Needs the Strategist rank";
        }

        if (hqChanged() && !GuildProfile.canSetHq()) {
            return "Moving the HQ needs the Chief rank";
        }

        return null;
    }

    public static synchronized boolean commit() {
        if (commitBlocker() != null) {
            return false;
        }

        List<Change> changes = changes();

        for (Change c : changes) {
            TerritorySession.setLevel(c.territory(), c.action(), c.to());
        }

        if (hqChanged()) {
            TerritorySession.setHqOf(state.hq());
        }

        WynnExtras.LOGGER.info("[GuildMap] Committed a preview of {} changes", changes.size());
        state = State.EMPTY;
        undo.clear();
        redo.clear();
        active = false;
        editing = null;
        version++;

        return true;
    }

    // Outcome

    public static synchronized Outcome before() {
        refreshOutcome();

        return before;
    }

    public static synchronized Outcome after() {
        refreshOutcome();

        return after;
    }

    private static void refreshOutcome() {
        long key = (((long) version * 31 + GuildProfile.version()) * 31 + TerritorySession.version()) * 31
                + TerritoryStore.INSTANCE.version();

        if (key == outcomeKey && before != null) {
            return;
        }

        outcomeKey = key;
        before = outcome(false);
        after = outcome(true);
    }

    private static Outcome outcome(boolean preview) {
        Map<String, Long> production = zeros();
        Map<String, Long> usage = zeros();
        Map<String, Long> hqCapacity = zeros();
        Set<String> claim = claim(preview);

        for (String territory : claim) {
            ToIntFunction<QuickAction> levels = levels(territory, preview);
            boolean hq = isHq(territory, preview);
            double treasury = treasury(territory);
            StaticEngine.Result r = StaticEngine.calculate(levels, hq, treasury, base(territory));

            for (String type : GuildUsage.RESOURCES) {
                production.merge(type, Math.round(r.production().get(type)), Long::sum);
                usage.merge(type, Math.round(r.cost().get(type)), Long::sum);

                if (hq) {
                    hqCapacity.put(type, Math.round(r.capacity().get(type)));
                }
            }
        }

        for (Map.Entry<String, GuildProfile.ResourceOutput> e : GuildProfile.output().entrySet()) {
            production.computeIfPresent(e.getKey(), (k, v) -> v + e.getValue().tribute());
        }

        return new Outcome(production, usage, hqCapacity, claim.size());
    }

    private static Set<String> claim(boolean preview) {
        Set<String> claim = new LinkedHashSet<>();

        for (GuildProfile.TerritoryDetail detail : GuildProfile.details()) {
            claim.add(detail.name());
        }

        if (preview) {
            claim.removeAll(state.removed());
            claim.addAll(state.added());
        }

        return claim;
    }

    private static ToIntFunction<QuickAction> levels(String territory, boolean preview) {
        if (preview) {
            return a -> level(territory, a);
        }

        return a -> baseline(territory, a);
    }

    /** Treasury bonus in percent: the guild's own read, a new claim's none */
    private static double treasury(String territory) {
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(territory);

        if (detail != null && detail.treasuryBonus() != null) {
            return detail.treasuryBonus();
        }

        return 0;
    }

    /** Base production per hour: from the API, else worked back from what the territory makes now */
    private static Map<String, Long> base(String territory) {
        Map<String, Long> out = new HashMap<>();
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(territory);
        List<ResourceInfo> made = List.of();
        ToIntFunction<QuickAction> levels = a -> 0;
        double treasury = 0;

        if (detail != null) {
            made = detail.resources();
            levels = a -> TerritorySession.queuedLevel(territory, a);
            treasury = treasury(territory);
        } else {
            TerritoryView view = views().get(territory);

            if (view != null) {
                made = view.resources();
                levels = foreignLevels(territory);
                TerritoryEcon.Treasury t = TerritoryEcon.treasury(territory);

                if (t != null) {
                    treasury = t.bonus();
                }
            }
        }

        for (String type : GuildUsage.RESOURCES) {
            long api = TerritoryState.baseGeneration(territory, type);

            if (api >= 0) {
                out.put(type, api);

                continue;
            }

            for (ResourceInfo r : made) {
                if (r.type().equals(type)) {
                    long base = StaticEngine.baseFrom(type, r.generation(), levels, treasury);

                    if (base > 0) {
                        out.put(type, base);
                    }
                }
            }
        }

        return out;
    }

    /** What another guild's territory likely runs, to tell its base production from what it makes */
    private static ToIntFunction<QuickAction> foreignLevels(String territory) {
        TerritoryEcon.Upgrades resources = TerritoryEcon.resourceUpgrades(territory);
        TerritoryEcon.Upgrades emeralds = TerritoryEcon.emeraldUpgrades(territory);

        return a -> {
            if (resources != null && a.id().equals("efficient_resources")) {
                return resources.efficient();
            }

            if (resources != null && a.id().equals("resource_rate")) {
                return resources.rate();
            }

            if (emeralds != null && a.id().equals("efficient_emeralds")) {
                return emeralds.efficient();
            }

            if (emeralds != null && a.id().equals("emerald_rate")) {
                return emeralds.rate();
            }

            return 0;
        };
    }

    // Towers

    /** A territory's tower as the game has it ({@code preview} false) or as the preview leaves it; null without routes */
    public static synchronized TerritoryDefence.Stats tower(String territory, boolean preview) {
        Map<String, TerritoryView> views = views();
        TerritoryView t = views.get(territory);

        if (t == null) {
            return null;
        }

        Set<String> claim = claim(preview);
        ToIntFunction<QuickAction> levels = levels(territory, preview);
        TerritoryDefence.Levels l = new TerritoryDefence.Levels(at(levels, "damage"), at(levels, "attack"),
                at(levels, "health"), at(levels, "defence"), at(levels, "minions"), at(levels, "multi"),
                at(levels, "aura"), at(levels, "volley"), true);
        boolean hq = isHq(territory, preview);
        int externals = 0;

        if (hq) {
            externals = within(t, claim, views, 3);
        }

        return TerritoryDefence.towerStats(l, within(t, claim, views, 1), hq, externals);
    }

    private static int at(ToIntFunction<QuickAction> levels, String id) {
        return levels.applyAsInt(StaticEngine.action(id));
    }

    /** Claimed territories reachable within {@code depth} route steps, through claimed territories only */
    private static int within(TerritoryView start, Set<String> claim, Map<String, TerritoryView> views, int depth) {
        Set<String> seen = new HashSet<>();
        List<TerritoryView> frontier = List.of(start);
        seen.add(start.name());
        int count = 0;

        for (int d = 0; d < depth; d++) {
            List<TerritoryView> next = new ArrayList<>();

            for (TerritoryView t : frontier) {
                for (String name : t.routes()) {
                    TerritoryView linked = views.get(name);

                    if (linked == null || !claim.contains(name) || !seen.add(name)) {
                        continue;
                    }

                    next.add(linked);
                    count++;
                }
            }

            frontier = next;
        }

        return count;
    }

    private static Map<String, TerritoryView> views() {
        int v = TerritoryStore.INSTANCE.version();

        if (v != viewsVersion) {
            Map<String, TerritoryView> map = new HashMap<>();

            for (TerritoryView t : TerritoryStore.INSTANCE.resolve()) {
                map.put(t.name(), t);
            }

            byName = map;
            viewsVersion = v;
        }

        return byName;
    }

    // Saved previews

    public static synchronized List<SavedInfo> saved() {
        List<SavedInfo> out = new ArrayList<>();

        for (Saved s : savedList()) {
            int changes = 0;

            for (Map<String, Integer> levels : s.levels.values()) {
                changes += levels.size();
            }

            out.add(new SavedInfo(s.name, s.savedAt, changes, s.added.size() + s.removed.size()));
        }

        return out;
    }

    public static synchronized void save(String name) {
        String trimmed = name.trim();

        if (trimmed.isEmpty()) {
            return;
        }

        Saved s = new Saved();
        s.name = trimmed;
        s.savedAt = System.currentTimeMillis();
        s.levels = copy(state.levels());
        s.added = new ArrayList<>(state.added());
        s.removed = new ArrayList<>(state.removed());
        s.hq = state.hq();
        List<Saved> list = savedList();
        int at = 0;

        for (int i = 0; i < list.size(); i++) {
            Saved o = list.get(i);

            if (o.name.equalsIgnoreCase(trimmed) || editing != null && o.name.equalsIgnoreCase(editing)) {
                at = i;

                break;
            }
        }

        list.removeIf(o -> o.name.equalsIgnoreCase(trimmed) || editing != null && o.name.equalsIgnoreCase(editing));
        list.add(Math.min(at, list.size()), s);
        editing = trimmed;
        write();
    }

    /** The stash entry being edited, null when the preview is not one */
    public static synchronized String editing() {
        return editing;
    }

    public static synchronized void stopEditing() {
        editing = null;
        version++;
    }

    /** Loads a stash entry so that saving writes it back */
    public static synchronized void edit(String name) {
        load(name);

        for (Saved s : savedList()) {
            if (s.name.equalsIgnoreCase(name)) {
                editing = s.name;
            }
        }
    }

    /** What a stash entry changes, one line each, for its tooltip */
    public static synchronized List<String> describe(String name) {
        List<String> out = new ArrayList<>();

        for (Saved s : savedList()) {
            if (!s.name.equalsIgnoreCase(name)) {
                continue;
            }

            for (String t : s.added) {
                out.add("+ " + t);
            }

            for (String t : s.removed) {
                out.add("- " + t);
            }

            if (s.hq != null) {
                out.add("HQ: " + s.hq);
            }

            List<String> territories = new ArrayList<>(s.levels.keySet());
            territories.sort(String.CASE_INSENSITIVE_ORDER);

            for (String t : territories) {
                Map<String, Integer> levels = s.levels.get(t);

                for (QuickAction action : TerritorySession.ACTIONS) {
                    Integer level = levels.get(action.id());

                    if (level != null) {
                        out.add(t + ": " + action.label() + " " + baseline(t, action) + " -> " + level);
                    }
                }
            }
        }

        return out;
    }

    /** Replaces the preview with a saved one; undo brings back what was there */
    public static synchronized void load(String name) {
        editing = null;

        for (Saved s : savedList()) {
            if (!s.name.equalsIgnoreCase(name)) {
                continue;
            }

            Map<String, Map<String, Integer>> levels = new LinkedHashMap<>();

            for (Map.Entry<String, Map<String, Integer>> e : s.levels.entrySet()) {
                levels.put(e.getKey(), Map.copyOf(e.getValue()));
            }

            active = true;
            apply(new State(Map.copyOf(levels), Set.copyOf(s.added), Set.copyOf(s.removed), s.hq));
            version++;

            return;
        }
    }

    public static synchronized void delete(String name) {
        if (editing != null && editing.equalsIgnoreCase(name)) {
            editing = null;
        }

        if (savedList().removeIf(s -> s.name.equalsIgnoreCase(name))) {
            write();
            version++;
        }
    }

    private static List<Saved> savedList() {
        if (saved != null) {
            return saved;
        }

        saved = new ArrayList<>();

        try {
            if (Files.exists(file())) {
                SavedFile read = GSON.fromJson(Files.readString(file()), SavedFile.class);

                if (read != null && read.previews != null) {
                    for (Saved s : read.previews) {
                        if (s != null && s.name != null) {
                            if (s.levels == null) {
                                s.levels = new LinkedHashMap<>();
                            }

                            if (s.added == null) {
                                s.added = new ArrayList<>();
                            }

                            if (s.removed == null) {
                                s.removed = new ArrayList<>();
                            }

                            saved.add(s);
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            WynnExtras.LOGGER.warn("[GuildMap] Could not read saved previews", e);
        }

        return saved;
    }

    private static void write() {
        SavedFile out = new SavedFile();
        out.previews = savedList();

        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(out));
        } catch (IOException e) {
            WynnExtras.LOGGER.warn("[GuildMap] Could not save previews", e);
        }

        version++;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("wynnextras").resolve("guildmap_previews.json");
    }

    private static Map<String, Map<String, Integer>> copy(Map<String, Map<String, Integer>> levels) {
        Map<String, Map<String, Integer>> out = new LinkedHashMap<>();

        for (Map.Entry<String, Map<String, Integer>> e : levels.entrySet()) {
            out.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
        }

        return out;
    }

    private static Map<String, Long> zeros() {
        Map<String, Long> map = new LinkedHashMap<>();

        for (String type : GuildUsage.RESOURCES) {
            map.put(type, 0L);
        }

        return map;
    }
}
