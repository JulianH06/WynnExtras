package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.wynncraft.state.TerritoryState;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Treasury bonus and production upgrades for every claimed territory. The player's own come from the guild menu;
 * the rest are estimated the way RueaES models the economy and checked against the API's production
 */
public final class TerritoryEcon {
    /** A treasury bonus in percent; not {@code certain} when only estimated */
    public record Treasury(double bonus, boolean certain) {}

    /** Efficient and Rate upgrade levels for one side of production; not {@code certain} when only estimated */
    public record Upgrades(int efficient, int rate, boolean certain) {}

    // Treasury bonus in percent by route length class (up to 3, 4, 5, 6, 7 or more) and level (Very Low .. Very High)
    private static final double[][] TREASURY_BONUS = {
            {0, 10, 20, 25, 30},
            {0, 8.5, 17, 21.25, 25.5},
            {0, 7, 14, 17.5, 21},
            {0, 5.5, 11, 13.75, 16.5},
            {0, 4, 8, 10, 12},
    };
    private static final String[] LEVELS = {"Very Low", "Low", "Medium", "High", "Very High"};
    // Time held at which each level after Very Low starts
    private static final Duration[] LEVEL_STARTS = {
            Duration.ofHours(1), Duration.ofDays(1), Duration.ofDays(5), Duration.ofDays(12)
    };
    private static final Duration LEVEL_EDGE = Duration.ofMinutes(5);

    private static final double[] EFFICIENT_RESOURCES = {1, 1.5, 2, 2.5, 3, 3.5, 4};
    private static final double[] EFFICIENT_EMERALDS = {1, 1.35, 2, 4};
    private static final double[] RATE_SECONDS = {4, 3, 2, 1};
    private static final double FIT_TOLERANCE = 0.004;
    // Passing another guild's territory costs tax, so routes avoid it like this many own territories
    private static final int FOREIGN_COST = 1000;

    private static List<TerritoryView> cachedFor;
    private static Map<String, Treasury> treasury = Map.of();
    private static Map<String, Upgrades> resourceUpgrades = Map.of();
    private static Map<String, Upgrades> emeraldUpgrades = Map.of();

    private TerritoryEcon() {}

    /** Recomputes everything when {@code views} is a new list; call before reading */
    public static synchronized void update(List<TerritoryView> views) {
        if (views == cachedFor) {
            return;
        }

        cachedFor = views;
        Map<String, Integer> lengths = routeLengths(views);
        Map<String, Treasury> nextTreasury = new HashMap<>();
        Map<String, Upgrades> nextResource = new HashMap<>();
        Map<String, Upgrades> nextEmerald = new HashMap<>();

        for (TerritoryView t : views) {
            Treasury estimate = estimateTreasury(t, lengths.get(t.name()));

            if (estimate == null) {
                continue;
            }

            nextTreasury.put(t.name(), estimate);

            Upgrades resource = inferUpgrades(t, estimate, false);
            Upgrades emerald = inferUpgrades(t, estimate, true);

            if (resource != null) {
                nextResource.put(t.name(), resource);
            }

            if (emerald != null) {
                nextEmerald.put(t.name(), emerald);
            }
        }

        treasury = nextTreasury;
        resourceUpgrades = nextResource;
        emeraldUpgrades = nextEmerald;
    }

    public static synchronized Treasury treasury(String territory) {
        return treasury.get(territory);
    }

    /** Inferred resource upgrades of a territory outside the player's guild, null when none are seen */
    public static synchronized Upgrades resourceUpgrades(String territory) {
        return resourceUpgrades.get(territory);
    }

    /** Inferred emerald upgrades of a territory outside the player's guild, null when none are seen */
    public static synchronized Upgrades emeraldUpgrades(String territory) {
        return emeraldUpgrades.get(territory);
    }

    /** Storage of a produced resource is full, which Wynncraft reports as Over Production; never for headquarters */
    public static boolean overflowing(TerritoryView t) {
        if (t.headquarters()) {
            return false;
        }

        for (ResourceInfo r : t.resources()) {
            if (r.generation() <= 0) {
                continue;
            }

            long stored = r.stored(), limit = r.limit();
            long[] api = TerritoryState.storage(t.name(), r.type());

            // The API reports storage for every guild; advancements may not
            if (limit <= 0 && api != null) {
                stored = api[0];
                limit = api[1];
            }

            if (limit > 0 && stored >= limit) {
                return true;
            }
        }

        return false;
    }

    // Treasury

    private static Treasury estimateTreasury(TerritoryView t, Integer routeLength) {
        if (t.guild() == null || t.prefix() == null || t.prefix().isEmpty()) {
            return null;
        }

        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

        if (detail != null && detail.treasuryBonus() != null && GuildProfile.owns(t)) {
            return new Treasury(detail.treasuryBonus(), true);
        }

        boolean certain = true;
        int level = levelIndex(t.treasury());
        int heldLevel = -1;

        if (t.acquired() != null) {
            Duration held = Duration.between(t.acquired(), Instant.now());
            heldLevel = levelFromHeld(held);

            // Close to a level change the shown level may be about to move
            if (nearLevelEdge(held)) {
                certain = false;
            }
        }

        if (level < 0) {
            level = heldLevel;
            certain = false;
        } else if (heldLevel >= 0 && heldLevel != level) {
            certain = false;
        }

        if (level < 0) {
            return null;
        }

        if (level == 0) {
            return new Treasury(0, certain);
        }

        int graphClass = -1;

        if (routeLength != null) {
            graphClass = lengthClass(routeLength);
        }

        List<Integer> fits = new ArrayList<>();

        for (int c = 0; c < TREASURY_BONUS.length; c++) {
            if (fitsProduction(t, TREASURY_BONUS[c][level])) {
                fits.add(c);
            }
        }

        int chosen;

        if (graphClass >= 0 && (fits.isEmpty() || fits.contains(graphClass))) {
            chosen = graphClass;

            // The server's own numbers back up the route, or there are none to check against
            if (fits.isEmpty()) {
                certain = false;
            }
        } else if (fits.size() == 1) {
            // The route RueaES would pick differs from the server's; production decides
            chosen = fits.getFirst();
        } else if (!fits.isEmpty()) {
            chosen = fits.getFirst();
            certain = false;
        } else {
            chosen = TREASURY_BONUS.length - 1;
            certain = false;
        }

        return new Treasury(TREASURY_BONUS[chosen][level], certain);
    }

    /** True when every produced resource's output is its base times this treasury times some upgrade multiplier */
    private static boolean fitsProduction(TerritoryView t, double bonus) {
        boolean checked = false;

        for (ResourceInfo r : t.resources()) {
            long base = TerritoryState.baseGeneration(t.name(), r.type());

            if (r.generation() <= 0 || base <= 0) {
                continue;
            }

            double multiplier = r.generation() / (base * (1 + bonus / 100));
            double[] efficient = EFFICIENT_RESOURCES;

            if ("EMERALDS".equals(r.type())) {
                efficient = EFFICIENT_EMERALDS;
            }

            if (matches(multiplier, efficient).isEmpty()) {
                return false;
            }

            checked = true;
        }

        return checked;
    }

    private static int levelIndex(String level) {
        if (level == null) {
            return -1;
        }

        for (int i = 0; i < LEVELS.length; i++) {
            if (LEVELS[i].equalsIgnoreCase(level.trim())) {
                return i;
            }
        }

        return -1;
    }

    private static int levelFromHeld(Duration held) {
        int level = 0;

        for (Duration start : LEVEL_STARTS) {
            if (held.compareTo(start) >= 0) {
                level++;
            }
        }

        return level;
    }

    private static boolean nearLevelEdge(Duration held) {
        for (Duration start : LEVEL_STARTS) {
            if (held.minus(start).abs().compareTo(LEVEL_EDGE) <= 0) {
                return true;
            }
        }

        return false;
    }

    /** Route length counts the territory itself and the HQ, as RueaES does; the HQ is 0 */
    private static int lengthClass(int length) {
        if (length <= 3) {
            return 0;
        }

        return Math.min(length, 7) - 3;
    }

    /**
     * Route length from every territory to its guild's HQ along trade links. Like the cheapest routing, a route
     * avoids other guilds' territories where it can and is otherwise as short as possible
     */
    private static Map<String, Integer> routeLengths(List<TerritoryView> views) {
        Map<String, TerritoryView> byName = new HashMap<>();
        Map<String, Set<String>> links = new HashMap<>();

        for (TerritoryView t : views) {
            byName.put(t.name(), t);
        }

        for (TerritoryView t : views) {
            for (String other : t.routes()) {
                if (!byName.containsKey(other)) {
                    continue;
                }

                links.computeIfAbsent(t.name(), k -> new HashSet<>()).add(other);
                links.computeIfAbsent(other, k -> new HashSet<>()).add(t.name());
            }
        }

        Map<String, Integer> lengths = new HashMap<>();

        for (TerritoryView hq : views) {
            if (!hq.headquarters() || hq.prefix() == null || hq.prefix().isEmpty()) {
                continue;
            }

            lengths.put(hq.name(), 0);

            for (Map.Entry<String, Integer> e : hopsFrom(hq, byName, links).entrySet()) {
                TerritoryView t = byName.get(e.getKey());

                if (t == null || !hq.prefix().equals(t.prefix()) || t.headquarters()) {
                    continue;
                }

                lengths.put(t.name(), e.getValue() + 1);
            }
        }

        return lengths;
    }

    /** Hops from the HQ, cheapest first: each other guild's territory passed costs {@link #FOREIGN_COST} hops */
    private static Map<String, Integer> hopsFrom(TerritoryView hq, Map<String, TerritoryView> byName,
                                                 Map<String, Set<String>> links) {
        record Step(String name, int cost, int hops) {}

        Map<String, Integer> best = new HashMap<>();
        Map<String, Integer> hops = new HashMap<>();
        PriorityQueue<Step> queue = new PriorityQueue<>(Comparator.comparingInt(Step::cost));
        queue.add(new Step(hq.name(), 0, 0));
        best.put(hq.name(), 0);

        while (!queue.isEmpty()) {
            Step step = queue.poll();

            if (step.cost() > best.getOrDefault(step.name(), Integer.MAX_VALUE)) {
                continue;
            }

            hops.put(step.name(), step.hops());

            for (String next : links.getOrDefault(step.name(), Set.of())) {
                TerritoryView n = byName.get(next);
                int cost = step.cost() + 1;

                if (n == null || !hq.prefix().equals(n.prefix())) {
                    cost = step.cost() + FOREIGN_COST;
                }

                if (cost < best.getOrDefault(next, Integer.MAX_VALUE)) {
                    best.put(next, cost);
                    queue.add(new Step(next, cost, step.hops() + 1));
                }
            }
        }

        return hops;
    }

    // Upgrades

    /** Efficient and Rate levels whose multiplier explains the output, for territories outside the player's guild */
    private static Upgrades inferUpgrades(TerritoryView t, Treasury estimate, boolean emeralds) {
        if (GuildProfile.owns(t) && GuildProfile.detail(t.name()) != null) {
            return null;
        }

        long generation = 0, base = 0;

        for (ResourceInfo r : t.resources()) {
            boolean emerald = "EMERALDS".equals(r.type());

            if (emerald != emeralds || r.generation() <= generation) {
                continue;
            }

            long b = TerritoryState.baseGeneration(t.name(), r.type());

            if (b > 0) {
                generation = r.generation();
                base = b;
            }
        }

        if (generation <= 0) {
            return null;
        }

        double[] efficient = EFFICIENT_RESOURCES;

        if (emeralds) {
            efficient = EFFICIENT_EMERALDS;
        }

        double multiplier = generation / (base * (1 + estimate.bonus() / 100));
        List<int[]> combos = matches(multiplier, efficient);

        if (combos.isEmpty()) {
            return null;
        }

        int[] pick = combos.getFirst();

        if (pick[0] == 0 && pick[1] == 0) {
            return null;
        }

        return new Upgrades(pick[0], pick[1], combos.size() == 1 && estimate.certain());
    }

    /**
     * Every (efficient, rate) level pair whose multiplier matches, highest Rate first since that is usually
     * bought first
     */
    private static List<int[]> matches(double multiplier, double[] efficient) {
        List<int[]> found = new ArrayList<>();

        for (int rate = RATE_SECONDS.length - 1; rate >= 0; rate--) {
            for (int eff = 0; eff < efficient.length; eff++) {
                double expected = efficient[eff] * 4 / RATE_SECONDS[rate];

                if (Math.abs(multiplier - expected) <= expected * FIT_TOLERANCE) {
                    found.add(new int[]{eff, rate});
                }
            }
        }

        return found;
    }
}
